package com.ruoyi.userapi.service.impl;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import com.alibaba.fastjson2.JSON;
import com.alibaba.fastjson2.JSONObject;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.conditions.update.LambdaUpdateWrapper;
import com.ruoyi.common.exception.ServiceException;
import com.ruoyi.common.utils.DateUtils;
import com.ruoyi.common.utils.StringUtils;
import com.ruoyi.merchant.domain.BizOrder;
import com.ruoyi.merchant.domain.BizOrderDelivery;
import com.ruoyi.merchant.domain.BizOrderItem;
import com.ruoyi.merchant.domain.BizRider;
import com.ruoyi.merchant.domain.BizShopInfo;
import com.ruoyi.merchant.mapper.BizOrderDeliveryMapper;
import com.ruoyi.merchant.mapper.BizOrderItemMapper;
import com.ruoyi.merchant.mapper.BizOrderMapper;
import com.ruoyi.merchant.mapper.BizRiderMapper;
import com.ruoyi.merchant.mapper.BizShopInfoMapper;
import com.ruoyi.userapi.domain.vo.OrderTrackVo;
import com.ruoyi.userapi.domain.vo.RiderOrderVo;
import com.ruoyi.userapi.domain.vo.RiderPoolVo;
import com.ruoyi.userapi.mq.TakeoutMqProducer;
import com.ruoyi.userapi.service.ApiRiderService;
import org.springframework.data.redis.core.StringRedisTemplate;

/**
 * 小程序骑手服务实现（四期 T36）。
 * 状态流转编码依据与商家端 MerchantOrderServiceImpl 一致：条件更新 + 影响行数校验；
 * 骑手约束（rider_id=本人）与前置状态/refund_status 在同一条 update 里原子校验，
 * A 骑手无法操作 B 骑手订单，退款审核中（refund_status=1）主状态冻结、流转暂停。
 *
 * @author 阿婆干饭社
 */
@Service
public class ApiRiderServiceImpl implements ApiRiderService
{
    private static final Logger log = LoggerFactory.getLogger(ApiRiderServiceImpl.class);

    /** 主状态字典（与 SQL 注释/商家端/小程序三端一致） */
    public static final int STATUS_READY = 3;
    public static final int STATUS_DELIVERING = 4;
    public static final int STATUS_FINISHED = 5;
    public static final int STATUS_CANCELLED = 6;

    private static final int TYPE_TAKEOUT = 2;

    /** 骑手实时位置 Redis 键前缀（value=JSON，TTL 90 秒，骑手端 10-15 秒上报一次自然续期） */
    public static final String KEY_RIDER_LOC = "rider:loc:";
    /** 位置落库节流键（60 秒 setIfAbsent 成功才落库一次） */
    private static final String KEY_RIDER_LOC_PERSIST = "rider:loc:persist:";
    private static final long LOC_TTL_SECONDS = 90;
    private static final long LOC_PERSIST_INTERVAL_SECONDS = 60;

    @Autowired
    private BizOrderMapper orderMapper;

    @Autowired
    private BizOrderItemMapper orderItemMapper;

    @Autowired
    private BizRiderMapper riderMapper;

    @Autowired
    private BizOrderDeliveryMapper deliveryMapper;

    @Autowired
    private BizShopInfoMapper shopMapper;

    /** MQ 生产者：rocketmq.enabled=false 时不注入（降级运行） */
    @Autowired(required = false)
    private TakeoutMqProducer mqProducer;

    /** 骑手实时位置 Redis（StringRedisTemplate：纯字符串 JSON，与节流键同序列化口径） */
    @Autowired
    private StringRedisTemplate stringRedisTemplate;

    @Override
    public BizRider profile(Long memberId)
    {
        return riderMapper.selectOne(new LambdaQueryWrapper<BizRider>()
                .eq(BizRider::getMemberId, memberId).last("limit 1"));
    }

    @Override
    public List<RiderPoolVo> pool()
    {
        List<BizOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getStatus, STATUS_READY)
                .eq(BizOrder::getDeliveryType, TYPE_TAKEOUT)
                .eq(BizOrder::getRefundStatus, 0)
                .isNull(BizOrder::getRiderId)
                .orderByAsc(BizOrder::getId)
                .last("limit 20"));
        if (orders.isEmpty())
        {
            return List.of();
        }
        // 菜品摘要（一次查全，按订单分组）
        List<Long> orderIds = orders.stream().map(BizOrder::getId).collect(Collectors.toList());
        Map<Long, List<BizOrderItem>> itemsMap = orderItemMapper.selectList(new LambdaQueryWrapper<BizOrderItem>()
                .in(BizOrderItem::getOrderId, orderIds).orderByAsc(BizOrderItem::getId))
                .stream().collect(Collectors.groupingBy(BizOrderItem::getOrderId));
        // 单店店铺坐标（距离计算用；历史数据未维护坐标时距离为 null）
        BizShopInfo shop = shopMapper.selectList(new LambdaQueryWrapper<BizShopInfo>()
                .last("limit 1")).stream().findFirst().orElse(null);

        List<RiderPoolVo> result = new ArrayList<>(orders.size());
        for (BizOrder o : orders)
        {
            result.add(buildPoolVo(o, itemsMap.get(o.getId()), shop));
        }
        return result;
    }

    @Override
    @Transactional
    public void grab(Long orderId, Long memberId)
    {
        BizRider rider = requireAcceptingRider(memberId);
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        // 重复点击幂等：该单已是本人抢的，直接成功返回
        if (order.getRiderId() != null && order.getRiderId().equals(rider.getId()))
        {
            return;
        }
        // 条件更新防并发重复抢：where 未分配 + 待取餐 + 无退款 + 外卖，原子改归属
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<BizOrder>()
                .eq(BizOrder::getId, orderId)
                .eq(BizOrder::getStatus, STATUS_READY)
                .eq(BizOrder::getRefundStatus, 0)
                .eq(BizOrder::getDeliveryType, TYPE_TAKEOUT)
                .isNull(BizOrder::getRiderId)
                .set(BizOrder::getRiderId, rider.getId())
                .set(BizOrder::getUpdateTime, DateUtils.getNowDate()));
        if (rows == 0)
        {
            if (order.getRiderId() != null)
            {
                throw new ServiceException("手慢了，该单已被其他骑手抢走");
            }
            if (order.getRefundStatus() != null && order.getRefundStatus() == 1)
            {
                throw new ServiceException("订单退款审核中，暂停抢单");
            }
            throw new ServiceException("抢单失败：订单当前为【" + statusText(order.getStatus()) + "】，不满足抢单条件");
        }
        // 抢单成功写配送单（此时已独占该单，无并发；uk_biz_delivery_order 兜底防重复）
        Date now = DateUtils.getNowDate();
        BizOrderDelivery delivery = new BizOrderDelivery();
        delivery.setOrderId(orderId);
        delivery.setOrderNo(order.getOrderNo());
        delivery.setRiderId(rider.getId());
        delivery.setGrabTime(now);
        delivery.setCreateTime(now);
        delivery.setUpdateTime(now);
        try
        {
            deliveryMapper.insert(delivery);
        }
        catch (DuplicateKeyException e)
        {
            // 极端场景兜底（网络重试二次进入且条件更新恰好成功）：保持幂等
            log.warn("[骑手抢单] 配送单已存在，跳过重复插入：orderId={}", orderId);
        }
        log.info("[骑手抢单] rider={}({}) 抢到 orderNo={}", rider.getRiderName(), rider.getId(), order.getOrderNo());
        // 抢单不改变主状态（仍为 3 待取餐），不发 order-status-changed；用户端经 /track 轮询感知骑手
    }

    @Override
    @Transactional
    public void pickup(Long orderId, Long memberId)
    {
        BizRider rider = requireRider(memberId);
        BizOrder order = requireOwnOrder(orderId, rider);
        transitionToDelivering(order, rider);
    }

    @Override
    @Transactional
    public void deliver(Long orderId, Long memberId)
    {
        BizRider rider = requireRider(memberId);
        BizOrder order = requireOwnOrder(orderId, rider);
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<BizOrder>()
                .eq(BizOrder::getId, orderId)
                .eq(BizOrder::getStatus, STATUS_DELIVERING)
                .eq(BizOrder::getRefundStatus, 0)
                .eq(BizOrder::getDeliveryType, TYPE_TAKEOUT)
                .eq(BizOrder::getRiderId, rider.getId())
                .set(BizOrder::getStatus, STATUS_FINISHED)
                .set(BizOrder::getDeliveredTime, DateUtils.getNowDate())
                .set(BizOrder::getUpdateTime, DateUtils.getNowDate()));
        if (rows == 0)
        {
            throw transitionFail(order, "送达");
        }
        deliveryMapper.update(null, new LambdaUpdateWrapper<BizOrderDelivery>()
                .eq(BizOrderDelivery::getOrderId, orderId)
                .eq(BizOrderDelivery::getRiderId, rider.getId())
                .set(BizOrderDelivery::getDeliveredTime, DateUtils.getNowDate())
                .set(BizOrderDelivery::getUpdateTime, DateUtils.getNowDate()));
        log.info("[骑手送达] rider={}({}) orderNo={} 4 -> 5", rider.getRiderName(), rider.getId(), order.getOrderNo());
        if (mqProducer != null)
        {
            mqProducer.sendOrderStatusChanged(order.getOrderNo(), STATUS_DELIVERING, STATUS_FINISHED);
        }
    }

    @Override
    public List<RiderOrderVo> myOrders(Long memberId, String scope)
    {
        BizRider rider = requireRider(memberId);
        boolean history = "history".equals(scope);
        List<BizOrder> orders = orderMapper.selectList(new LambdaQueryWrapper<BizOrder>()
                .eq(BizOrder::getRiderId, rider.getId())
                .in(BizOrder::getStatus, history ? List.of(STATUS_FINISHED, STATUS_CANCELLED)
                        : List.of(STATUS_READY, STATUS_DELIVERING))
                .orderByDesc(BizOrder::getId)
                .last("limit 50"));
        if (orders.isEmpty())
        {
            return List.of();
        }
        List<Long> orderIds = orders.stream().map(BizOrder::getId).collect(Collectors.toList());
        Map<Long, List<BizOrderItem>> itemsMap = orderItemMapper.selectList(new LambdaQueryWrapper<BizOrderItem>()
                .in(BizOrderItem::getOrderId, orderIds)).stream()
                .collect(Collectors.groupingBy(BizOrderItem::getOrderId));
        Map<Long, BizOrderDelivery> deliveryMap = deliveryMapper.selectList(new LambdaQueryWrapper<BizOrderDelivery>()
                .in(BizOrderDelivery::getOrderId, orderIds)
                .eq(BizOrderDelivery::getRiderId, rider.getId())).stream()
                .collect(Collectors.toMap(BizOrderDelivery::getOrderId, Function.identity(), (a, b) -> a));

        List<RiderOrderVo> result = new ArrayList<>(orders.size());
        for (BizOrder o : orders)
        {
            result.add(buildOrderVo(o, itemsMap.get(o.getId()), deliveryMap.get(o.getId())));
        }
        return result;
    }

    @Override
    public void reportLocation(Long memberId, Long orderId, BigDecimal longitude, BigDecimal latitude)
    {
        BizRider rider = requireRider(memberId);
        // 仅本人配送中（status=4）订单需要实时位置：抢单未取餐（3）骑手还在店内，取餐前后由取餐按钮驱动
        BizOrder order = requireOwnOrder(orderId, rider);
        if (order.getStatus() == null || order.getStatus() != STATUS_DELIVERING)
        {
            throw new ServiceException("订单不在配送中，无需上报位置");
        }
        if (longitude == null || latitude == null
                || longitude.doubleValue() < -180 || longitude.doubleValue() > 180
                || latitude.doubleValue() < -90 || latitude.doubleValue() > 90)
        {
            throw new ServiceException("坐标非法");
        }
        Date now = DateUtils.getNowDate();
        // 实时位置写 Redis（TTL 90 秒；上报失败不阻断，由库内节流坐标兜底）
        try
        {
            JSONObject loc = new JSONObject();
            loc.put("riderId", rider.getId());
            loc.put("orderId", orderId);
            loc.put("longitude", longitude);
            loc.put("latitude", latitude);
            loc.put("locationTime", now.getTime());
            stringRedisTemplate.opsForValue().set(KEY_RIDER_LOC + rider.getId(), loc.toJSONString(),
                    LOC_TTL_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        }
        catch (Exception e)
        {
            log.warn("[骑手定位] Redis 实时位置写入失败（库内节流坐标兜底）：riderId={}", rider.getId(), e);
        }
        // 60 秒节流冗余落库（Redis 不可用时降级为每次落库，保证轨迹可查）
        boolean shouldPersist = true;
        try
        {
            Boolean absent = stringRedisTemplate.opsForValue()
                    .setIfAbsent(KEY_RIDER_LOC_PERSIST + rider.getId(), String.valueOf(orderId),
                            LOC_PERSIST_INTERVAL_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
            // setIfAbsent 成功（键不存在）= 距上次落库已超 60 秒，本次落库
            shouldPersist = Boolean.TRUE.equals(absent);
        }
        catch (Exception e)
        {
            log.warn("[骑手定位] Redis 节流键写入失败（降级为每次落库）：riderId={}", rider.getId(), e);
        }
        if (shouldPersist)
        {
            deliveryMapper.update(null, new LambdaUpdateWrapper<BizOrderDelivery>()
                    .eq(BizOrderDelivery::getOrderId, orderId)
                    .eq(BizOrderDelivery::getRiderId, rider.getId())
                    .set(BizOrderDelivery::getRiderLongitude, longitude)
                    .set(BizOrderDelivery::getRiderLatitude, latitude)
                    .set(BizOrderDelivery::getLocationTime, now)
                    .set(BizOrderDelivery::getUpdateTime, now));
        }
    }

    @Override
    public OrderTrackVo track(Long orderId, Long memberId)
    {
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        // 隐私最小化：仅订单归属人可见（骑手侧有自己的 /api/rider/orders）
        if (order.getMemberId() == null || !order.getMemberId().equals(memberId))
        {
            throw new ServiceException("只能查看自己的订单");
        }
        OrderTrackVo vo = new OrderTrackVo();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setStatusText(statusText(order.getStatus()));
        vo.setDeliveryType(order.getDeliveryType());
        vo.setPayAmount(order.getPayAmount());
        vo.setCreateTime(order.getCreateTime());

        // 店铺（取餐点）坐标
        BizShopInfo shop = shopMapper.selectList(new LambdaQueryWrapper<BizShopInfo>()
                .last("limit 1")).stream().findFirst().orElse(null);
        if (shop != null)
        {
            OrderTrackVo.Shop shopVo = new OrderTrackVo.Shop();
            shopVo.setName(shop.getShopName());
            shopVo.setLongitude(shop.getLongitude());
            shopVo.setLatitude(shop.getLatitude());
            vo.setShop(shopVo);
        }

        // 目的地坐标（地址快照；老地址未选点无坐标）
        JSONObject snap = parseAddressSnapshot(order.getAddressSnapshot());
        if (snap != null)
        {
            OrderTrackVo.Destination dest = new OrderTrackVo.Destination();
            dest.setLongitude(snap.getBigDecimal("longitude"));
            dest.setLatitude(snap.getBigDecimal("latitude"));
            dest.setAddressText(joinAddress(snap));
            dest.setContactName(snap.getString("name"));
            dest.setContactPhone(snap.getString("phone"));
            vo.setDestination(dest);
        }

        // 配送时间线（订单流转时间 + 配送单骑手时间）
        OrderTrackVo.Timeline timeline = new OrderTrackVo.Timeline();
        timeline.setAcceptedTime(order.getAcceptTime());
        timeline.setReadyTime(order.getReadyTime());
        BizOrderDelivery delivery = deliveryMapper.selectOne(new LambdaQueryWrapper<BizOrderDelivery>()
                .eq(BizOrderDelivery::getOrderId, orderId).last("limit 1"));
        if (delivery != null)
        {
            timeline.setGrabTime(delivery.getGrabTime());
            timeline.setPickupTime(delivery.getPickupTime());
            timeline.setDeliveredTime(delivery.getDeliveredTime());
        }
        vo.setTimeline(timeline);

        // 骑手实时位置：仅配送中（status=4）返回；送达/取消/退款后位置窗口关闭
        if (order.getStatus() != null && order.getStatus() == STATUS_DELIVERING && order.getRiderId() != null)
        {
            BizRider rider = riderMapper.selectById(order.getRiderId());
            if (rider != null)
            {
                OrderTrackVo.Rider riderVo = new OrderTrackVo.Rider();
                riderVo.setName(rider.getRiderName());
                riderVo.setPhone(rider.getRiderPhone());
                riderVo.setLocation(resolveRiderLocation(rider.getId(), delivery));
                vo.setRider(riderVo);
            }
        }
        return vo;
    }

    /**
     * 骑手实时位置解析：Redis 实时坐标优先（realtime）；Redis 失效时用库内节流坐标兜底
     * （database，要求落库时间在 90 秒内）；都不可用返回 null，前端显示「位置暂不可用」。
     */
    private OrderTrackVo.Location resolveRiderLocation(Long riderId, BizOrderDelivery delivery)
    {
        try
        {
            String json = stringRedisTemplate.opsForValue().get(KEY_RIDER_LOC + riderId);
            if (StringUtils.isNotEmpty(json))
            {
                JSONObject loc = JSON.parseObject(json);
                OrderTrackVo.Location location = new OrderTrackVo.Location();
                location.setLongitude(loc.getBigDecimal("longitude"));
                location.setLatitude(loc.getBigDecimal("latitude"));
                location.setLocationTime(new Date(loc.getLongValue("locationTime")));
                location.setSource("realtime");
                return location;
            }
        }
        catch (Exception e)
        {
            log.warn("[骑手定位] Redis 实时位置读取失败（库内坐标兜底）：riderId={}", riderId, e);
        }
        // 库内节流坐标兜底：仅 90 秒内落库的才算可用（超期视为不可用，与 Redis TTL 同窗口）
        if (delivery != null && delivery.getLocationTime() != null
                && delivery.getRiderLongitude() != null && delivery.getRiderLatitude() != null)
        {
            long ageMs = System.currentTimeMillis() - delivery.getLocationTime().getTime();
            if (ageMs >= 0 && ageMs <= LOC_TTL_SECONDS * 1000)
            {
                OrderTrackVo.Location location = new OrderTrackVo.Location();
                location.setLongitude(delivery.getRiderLongitude());
                location.setLatitude(delivery.getRiderLatitude());
                location.setLocationTime(delivery.getLocationTime());
                location.setSource("database");
                return location;
            }
        }
        return null;
    }

    // ---------------- 内部方法 ----------------

    /** 骑手身份校验（查库命中才算骑手） */
    private BizRider requireRider(Long memberId)
    {
        BizRider rider = profile(memberId);
        if (rider == null)
        {
            throw new ServiceException("您还不是骑手，请联系商家绑定");
        }
        return rider;
    }

    /** 抢单要求接单开关开启（暂停接单 = 不接新单；已抢订单的取餐/送达不受影响） */
    private BizRider requireAcceptingRider(Long memberId)
    {
        BizRider rider = requireRider(memberId);
        if (rider.getAccepting() == null || rider.getAccepting() != 1)
        {
            throw new ServiceException("您已暂停接单，请联系商家开启");
        }
        return rider;
    }

    /** 骑手本人订单校验（A 骑手不能操作 B 骑手订单的友好提示；原子拦截在条件更新里兜底） */
    private BizOrder requireOwnOrder(Long orderId, BizRider rider)
    {
        BizOrder order = orderMapper.selectById(orderId);
        if (order == null)
        {
            throw new ServiceException("订单不存在");
        }
        if (order.getRiderId() == null || !order.getRiderId().equals(rider.getId()))
        {
            throw new ServiceException("只能操作自己抢的订单");
        }
        return order;
    }

    /** 取餐流转（3 -> 4）：与商家端「骑手已取餐」按钮同一条件更新语义，两入口天然互斥幂等 */
    private void transitionToDelivering(BizOrder order, BizRider rider)
    {
        int rows = orderMapper.update(null, new LambdaUpdateWrapper<BizOrder>()
                .eq(BizOrder::getId, order.getId())
                .eq(BizOrder::getStatus, STATUS_READY)
                .eq(BizOrder::getRefundStatus, 0)
                .eq(BizOrder::getDeliveryType, TYPE_TAKEOUT)
                .eq(BizOrder::getRiderId, rider.getId())
                .set(BizOrder::getStatus, STATUS_DELIVERING)
                .set(BizOrder::getPickedUpTime, DateUtils.getNowDate())
                .set(BizOrder::getUpdateTime, DateUtils.getNowDate()));
        if (rows == 0)
        {
            throw transitionFail(order, "取餐");
        }
        deliveryMapper.update(null, new LambdaUpdateWrapper<BizOrderDelivery>()
                .eq(BizOrderDelivery::getOrderId, order.getId())
                .eq(BizOrderDelivery::getRiderId, rider.getId())
                .set(BizOrderDelivery::getPickupTime, DateUtils.getNowDate())
                .set(BizOrderDelivery::getUpdateTime, DateUtils.getNowDate()));
        log.info("[骑手取餐] rider={}({}) orderNo={} 3 -> 4", rider.getRiderName(), rider.getId(), order.getOrderNo());
        if (mqProducer != null)
        {
            mqProducer.sendOrderStatusChanged(order.getOrderNo(), STATUS_READY, STATUS_DELIVERING);
        }
    }

    /** 流转失败的精确提示（幂等/非法流转/退款冻结） */
    private ServiceException transitionFail(BizOrder order, String actionName)
    {
        if (order.getRefundStatus() != null && order.getRefundStatus() == 1)
        {
            return new ServiceException("订单退款审核中，流转已暂停");
        }
        if (order.getRefundStatus() != null && order.getRefundStatus() == 2)
        {
            return new ServiceException("订单已退款（终态），禁止流转");
        }
        return new ServiceException("操作失败：订单当前为【" + statusText(order.getStatus()) + "】，无法" + actionName);
    }

    /** 主状态文案（与商家端字典一致） */
    private String statusText(Integer status)
    {
        if (status == null)
        {
            return "未知";
        }
        switch (status)
        {
            case 0: return "待支付";
            case 1: return "待接单";
            case 2: return "已接单制作中";
            case 3: return "已出餐待取餐";
            case 4: return "配送中";
            case 5: return "已完成";
            case 6: return "已取消";
            default: return "未知(" + status + ")";
        }
    }

    /** 抢单大厅 VO 组装（地址文本 / 菜品摘要 / 距离） */
    private RiderPoolVo buildPoolVo(BizOrder order, List<BizOrderItem> items, BizShopInfo shop)
    {
        RiderPoolVo vo = new RiderPoolVo();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setPayAmount(order.getPayAmount());
        vo.setDeliveryFee(order.getDeliveryFee());
        vo.setCreateTime(order.getCreateTime());
        JSONObject snap = parseAddressSnapshot(order.getAddressSnapshot());
        if (snap != null)
        {
            vo.setContactName(snap.getString("name"));
            vo.setContactPhone(snap.getString("phone"));
            vo.setAddressText(joinAddress(snap));
            // 店铺->收货地址直线距离（任一坐标缺失为 null，前端不展示）
            Double destLat = snap.getDouble("latitude");
            Double destLng = snap.getDouble("longitude");
            if (shop != null && shop.getLatitude() != null && shop.getLongitude() != null
                    && destLat != null && destLng != null)
            {
                vo.setDistanceKm(haversineKm(shop.getLatitude().doubleValue(), shop.getLongitude().doubleValue(),
                        destLat, destLng));
            }
        }
        vo.setGoodsSummary(buildGoodsSummary(items));
        return vo;
    }

    /** 我的配送 VO 组装（时间线取配送单） */
    private RiderOrderVo buildOrderVo(BizOrder order, List<BizOrderItem> items, BizOrderDelivery delivery)
    {
        RiderOrderVo vo = new RiderOrderVo();
        vo.setOrderId(order.getId());
        vo.setOrderNo(order.getOrderNo());
        vo.setStatus(order.getStatus());
        vo.setStatusText(statusText(order.getStatus()));
        vo.setPayAmount(order.getPayAmount());
        vo.setCreateTime(order.getCreateTime());
        JSONObject snap = parseAddressSnapshot(order.getAddressSnapshot());
        if (snap != null)
        {
            vo.setContactName(snap.getString("name"));
            vo.setContactPhone(snap.getString("phone"));
            vo.setAddressText(joinAddress(snap));
        }
        vo.setGoodsSummary(buildGoodsSummary(items));
        if (delivery != null)
        {
            vo.setGrabTime(delivery.getGrabTime());
            vo.setPickupTime(delivery.getPickupTime());
            vo.setDeliveredTime(delivery.getDeliveredTime());
        }
        return vo;
    }

    /** 地址快照解析（堂食/异常数据为 null） */
    private JSONObject parseAddressSnapshot(String snapshot)
    {
        if (snapshot == null || snapshot.isEmpty())
        {
            return null;
        }
        try
        {
            return JSON.parseObject(snapshot);
        }
        catch (Exception e)
        {
            log.warn("[骑手] 地址快照解析失败：{}", snapshot);
            return null;
        }
    }

    /** 省市区 + 详址拼接 */
    private String joinAddress(JSONObject snap)
    {
        return new StringBuilder()
                .append(snap.getString("province")).append(snap.getString("city"))
                .append(snap.getString("district")).append(snap.getString("detail"))
                .toString();
    }

    /** 菜品摘要：名(规格/口味) x数量，最多 3 条，其余以「等N件」收尾 */
    private String buildGoodsSummary(List<BizOrderItem> items)
    {
        if (items == null || items.isEmpty())
        {
            return "";
        }
        int showLimit = 3;
        StringBuilder sb = new StringBuilder();
        int total = 0;
        for (int i = 0; i < items.size(); i++)
        {
            BizOrderItem item = items.get(i);
            total += item.getQuantity() == null ? 0 : item.getQuantity();
            if (i >= showLimit)
            {
                break;
            }
            if (i > 0)
            {
                sb.append("、");
            }
            sb.append(item.getGoodsName());
            String specText = specText(item.getSpecFlavorJson());
            if (!specText.isEmpty())
            {
                sb.append('(').append(specText).append(')');
            }
            sb.append('x').append(item.getQuantity());
        }
        if (items.size() > showLimit)
        {
            sb.append(" 等共").append(total).append("件");
        }
        return sb.toString();
    }

    /** 规格/口味 JSON -> 展示文本（"大份/微辣"；解析失败忽略） */
    private String specText(String specFlavorJson)
    {
        if (specFlavorJson == null || specFlavorJson.isEmpty())
        {
            return "";
        }
        try
        {
            JSONObject json = JSON.parseObject(specFlavorJson);
            List<String> parts = new ArrayList<>();
            JSONObject spec = json.getJSONObject("spec");
            if (spec != null && spec.getString("name") != null)
            {
                parts.add(spec.getString("name"));
            }
            List<String> flavors = json.getObject("flavors", new com.alibaba.fastjson2.TypeReference<List<String>>() {});
            if (flavors != null)
            {
                parts.addAll(flavors);
            }
            return String.join("/", parts);
        }
        catch (Exception e)
        {
            return "";
        }
    }

    /** 球面两点直线距离（haversine，公里，一位小数） */
    private static BigDecimal haversineKm(double lat1, double lng1, double lat2, double lng2)
    {
        final double earthRadiusKm = 6371.0;
        double dLat = Math.toRadians(lat2 - lat1);
        double dLng = Math.toRadians(lng2 - lng1);
        double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
                + Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2))
                        * Math.sin(dLng / 2) * Math.sin(dLng / 2);
        double km = 2 * earthRadiusKm * Math.asin(Math.min(1.0, Math.sqrt(a)));
        return BigDecimal.valueOf(km).setScale(1, RoundingMode.HALF_UP);
    }
}
