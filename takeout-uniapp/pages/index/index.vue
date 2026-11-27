<template>
	<view class="page">
		<!-- 品牌头图（中文 Logo + 同色线稿插画） -->
		<view class="brand-hero">
			<view class="brand-logo">
				<text class="brand-letters">阿 婆</text>
				<text class="brand-word">干饭社</text>
			</view>
			<!-- 线稿场景：与 Logo 同为 $ap-primary 色的手绘插画 -->
			<image class="brand-scene-img" src="/static/images/brand-scene.svg" mode="widthFix" />
		</view>

		<!-- 门店信息卡片（设计稿风格：店名 + 营业标签 + 公告 + 分隔线 + 时间/电话） -->
		<view class="shop-card ap-card ap-press" @tap="goShopInfo">
			<view class="shop-name-row">
				<text class="seal">婆</text>
				<text class="shop-name">{{ shop.shopName || '阿婆干饭社' }}</text>
				<text :class="['tag-status', shop.businessStatus === 1 ? 'open' : 'closed']">
					{{ shop.businessStatus === 1 ? '营业中' : '已打烊' }}
				</text>
			</view>
			<text class="notice" v-if="shop.notice"><text class="apx apx-campaign"></text> {{ shop.notice }}</text>
			<view class="divider-line"></view>
			<view class="meta" v-if="shop.businessHours">
				<text><text class="apx apx-schedule"></text> {{ shop.businessHours }}</text>
				<text class="phone" @tap.stop="callShop" v-if="shop.phone"><text class="apx apx-call"></text> {{ shop.phone }}</text>
			</view>
		</view>

		<!-- 堂食 / 外卖切换（设计稿风格：胶囊分段 + 起送提示，保留全部交互） -->
		<view class="dining-bar">
			<view class="dining-switch">
				<view :class="['opt ap-press', dining.type === 'dine' ? 'active' : '']" @tap="switchDining('dine')">
					<text class="apx apx-ramen_dining"></text> 堂食
				</view>
				<view :class="['opt ap-press', dining.type === 'takeout' ? 'active' : '']" @tap="switchDining('takeout')">
					<text class="apx apx-two_wheeler"></text> 外卖配送
				</view>
			</view>
			<view v-if="dining.type === 'dine'" class="dining-tip" @tap="editTableNo">
				桌号：{{ dining.tableNo ? dining.tableNo + ' 号' : '点击选择' }} <text class="apx apx-edit"></text>
			</view>
			<view v-else class="dining-tip">
				起送 ¥{{ shop.minDeliveryAmount || 0 }} · 配送费 ¥{{ shop.deliveryFee || 0 }}
			</view>
		</view>

		<!-- 快捷入口（设计稿风格：圆形图标 + 文字 + 箭头，保留全部跳转） -->
		<view class="quick-entry ap-card ap-press" @tap="goOrders">
			<view class="entry-ico"><text class="apx apx-assignment"></text></view>
			<text class="entry-label">我的订单</text>
			<text class="entry-chev">›</text>
		</view>

		<view class="quick-entry ap-card ap-press" @tap="goFavorites">
			<view class="entry-ico"><text class="apx apx-favorite" style="color:#A79C8C"></text></view>
			<text class="entry-label">我的收藏</text>
			<text class="entry-chev">›</text>
		</view>

		<view class="quick-entry ap-card ap-press" @tap="goAiChat">
			<view class="entry-ico"><text class="apx apx-elderly"></text></view>
			<text class="entry-label">问问阿婆（AI 点餐助手）</text>
			<text class="entry-chev">›</text>
		</view>

		<!-- 骑手配送工作台入口（四期 T38：仅商家绑定的骑手可见） -->
		<view class="quick-entry ap-card ap-press" v-if="riderEntryVisible" @tap="goRider">
			<view class="entry-ico"><text class="apx apx-two_wheeler"></text></view>
			<text class="entry-label">骑手配送工作台</text>
			<text class="entry-chev">›</text>
		</view>

		<!-- 为你推荐（四期 T30/T31：登录走个性化推荐，游客走销量热度榜） -->
		<view class="reco-bar ap-card" v-if="recommends.length">
			<view class="reco-head">
				<text class="reco-title"><text class="apx apx-visibility"></text> 为你推荐</text>
				<text class="reco-sub">{{ recoSource === 'mine' ? '照你的口味挑的' : '店里人气 TOP' }}</text>
			</view>
			<scroll-view class="reco-scroll" scroll-x>
				<view
					class="reco-card ap-press"
					v-for="g in recommends"
					:key="'r-' + g.goodsId"
					@tap="goDetail({ id: g.goodsId })"
				>
					<image class="reco-img" :src="g.image" mode="aspectFill" />
					<text class="reco-name">{{ g.name }}</text>
					<view class="reco-bottom">
						<text class="reco-price">¥{{ g.price }}</text>
						<text class="reco-reason">{{ g.reason }}</text>
					</view>
				</view>
			</scroll-view>
		</view>

		<!-- 搜索 -->
		<view class="search-bar">
			<view class="search-box ap-card">
				<text class="search-icon apx apx-search"></text>
				<input
					class="search-input"
					v-model="keyword"
					placeholder="搜索菜品，如：盖饭"
					placeholder-class="search-placeholder"
					confirm-type="search"
					@confirm="doSearch"
				/>
				<text v-if="searchMode" class="clear apx apx-close" @tap="clearSearch"></text>
			</view>
			<view class="search-btn ap-press" @tap="doSearch">搜索</view>
		</view>

		<!-- 分类 chip -->
		<scroll-view class="cate-chips" scroll-x v-if="!searchMode">
			<view class="chips-inner">
				<view
					v-for="c in categories"
					:key="'chip-' + c.categoryId"
					:class="['chip', currentCateId === c.categoryId ? 'on' : '']"
					@tap="switchCate(c.categoryId)"
				>{{ c.categoryName }}</view>
			</view>
		</scroll-view>

		<!-- 主体：双列网格（按分类分组） -->
		<scroll-view
			class="goods-scroll"
			scroll-y
			v-if="!searchMode"
			:scroll-into-view="'cate-anchor-' + currentCateId"
			scroll-with-animation
			@scroll="onGoodsScroll"
		>
			<!-- 首屏骨架屏：菜单加载完成前占位，避免空白/空状态闪烁 -->
			<view v-if="menuLoading && !categories.length" class="menu-skeleton">
				<ap-skeleton variant="grid" :count="6" />
			</view>
			<view v-for="c in categories" :key="'block-' + c.categoryId" :id="'cate-anchor-' + c.categoryId">
				<view class="cate-title">{{ c.categoryName }}</view>
				<view class="goods-grid">
					<goods-card
						v-for="g in c.goodsList"
						:key="g.id"
						:goods="g"
						:favorited="favoriteIds.includes(g.id)"
						@open="goDetail"
						@add="onAddTap"
						@fav="onFavToggle"
					/>
				</view>
				<view v-if="!c.goodsList || !c.goodsList.length" class="empty-cate">
					该分类暂无在售菜品～
				</view>
			</view>
			<view v-if="!menuLoading && !categories.length" class="ap-empty">
				<text class="em apx apx-rice_bowl"></text>
				菜单准备中，稍后再来看看～
			</view>
			<view class="bottom-placeholder">— 阿婆说：要好好吃饭 —</view>
		</scroll-view>

		<!-- 搜索结果 -->
		<scroll-view class="search-result" scroll-y v-else>
			<view class="goods-grid">
				<goods-card
					v-for="g in searchResults"
					:key="'s-' + g.id"
					:goods="g"
					:favorited="favoriteIds.includes(g.id)"
					@open="goDetail"
					@add="onAddTap"
					@fav="onFavToggle"
				/>
			</view>
			<view v-if="searched && !searchResults.length" class="ap-empty">
				<text class="em apx apx-sentiment_dissatisfied"></text>
				没有找到相关菜品，换个关键词试试～
			</view>
		</scroll-view>

		<!-- 底部购物车栏（合计/角标弹跳/去结算） -->
		<cart-bar
			v-if="categories.length"
			:raised="true"
			:count="cartCount"
			:amount="cartAmount"
			button-text="去结算"
			@goCart="goCart"
			@checkout="goCart"
		/>

		<!-- 底部 tabbar（点单/订单/我的） -->
		<app-tabbar active="menu" />

		<!-- 加购抛物线飞入动画（微交互：商品飞向购物车） -->
		<view
			v-for="dot in flyDots"
			:key="dot.id"
			class="fly-dot"
			:style="{ left: dot.x + 'px', top: dot.y + 'px', transform: dot.moved ? 'translate(' + dot.tx + 'px,' + dot.ty + 'px) scale(0.4)' : 'translate(0,0)', opacity: dot.moved ? 0.3 : 1 }"
		><text class="apx apx-rice_bowl"></text></view>
	</view>
</template>

<script>
import { request, ensureLogin, getMember } from '@/utils/request'
import { getDining, setDining, setTableNo, parseSceneTableNo } from '@/utils/dining'

export default {
	data() {
		return {
			shop: {},                    // 店铺信息（含营业状态/配送费/起送价）
			categories: [],              // 分类 + 在售菜品
			menuLoading: true,           // 菜单首屏加载中（骨架屏占位）
			currentCateId: null,         // 当前选中分类
			cateOffsets: [],             // 右侧各分类区块 offsetTop（滚动联动）
			dining: { type: 'dine', tableNo: '' }, // 履约方式
			keyword: '',
			searchMode: false,
			searchResults: [],
			searched: false,
			searching: false,            // 搜索请求进行中（防连点重复请求）
			cartCount: 0,                // 购物车商品总数（底部栏角标）
			cartAmount: 0,               // 购物车有效合计金额
			flyDots: [],                 // 加购飞入动画点
			flySeq: 0,
			favoriteIds: [],             // T20 收藏的菜品ID集合（收藏状态展示）
			recommends: [],              // 四期 T31 为你推荐（RecommendVo 列表）
			recoSource: 'hot',           // 推荐来源：mine=个性化 / hot=热度兜底
			riderEntryVisible: false     // 四期 T38 骑手配送入口（登录且 isRider 才显示）
		}
	},
	onLoad(options) {
		// 扫码进入：scene 可携带桌号（堂食自动带入）
		const tableNo = parseSceneTableNo(options && options.scene)
		if (tableNo) {
			setTableNo(tableNo)
			uni.showToast({ title: '已带入桌号 ' + tableNo, icon: 'none' })
		}
		this.dining = getDining()
	},
	onShow() {
		this.dining = getDining()
		this.loadShop()
		this.loadMenu()
		this.loadCartSummary()
		this.loadFavorites()
		this.loadRecommends()
		this.loadRiderEntry()
	},
	onPullDownRefresh() {
		Promise.all([this.loadShop(), this.loadMenu()]).finally(() => uni.stopPullDownRefresh())
	},
	methods: {
		/** 店铺信息（走后端缓存） */
		async loadShop() {
			try {
				const body = await request({ url: '/api/shop/info', needAuth: false })
				this.shop = body.data || {}
			} catch (e) {
				console.warn('店铺信息加载失败:', e.message)
			}
		},
		/** 菜单列表（走后端缓存，售罄标记随列表下发） */
		async loadMenu() {
			this.menuLoading = true
			try {
				const body = await request({ url: '/api/menu/list', needAuth: false })
				this.categories = body.data || []
				if (this.categories.length && !this.currentCateId) {
					this.currentCateId = this.categories[0].categoryId
				}
				this.$nextTick(() => this.calcCateOffsets())
				// T12：菜单缓存不含实时库存，另取库存并合并到列表项（不缓存、直接查库）
				this.loadStock()
			} catch (e) {
				uni.showToast({ title: e.message || '菜单加载失败', icon: 'none' })
			} finally {
				this.menuLoading = false
			}
		},
		/** T12：批量拉取启用每日限量的菜品库存，合并 remainQty 到列表项 */
		async loadStock() {
			const limited = []
			this.categories.forEach(c => (c.goodsList || []).forEach(g => {
				if (g.dailyLimitEnabled) limited.push(g.id)
			}))
			if (!limited.length) return
			try {
				const body = await request({ url: '/api/goods/stock/batch?goodsIds=' + limited.join(','), needAuth: false })
				const stockMap = {}
				;(body.data || []).forEach(s => { stockMap[s.goodsId] = s })
				this.categories = this.categories.map(c => ({
					...c,
					goodsList: (c.goodsList || []).map(g => {
						const s = stockMap[g.id]
						if (!s) return g
						// 菜品级剩余：无规格用菜品级库存；有规格取各规格剩余之和
						const specRemain = (s.specs || []).reduce((sum, x) => sum + (x.remainQty || 0), 0)
						const remainQty = (s.specs && s.specs.length) ? specRemain : (s.remainQty === null ? undefined : s.remainQty)
						return { ...g, remainQty }
					})
				}))
			} catch (e) {
				console.warn('库存加载失败:', e.message)
			}
		},
		/** 计算各分类区块在滚动区内的 offsetTop（左侧高亮联动用） */
		calcCateOffsets() {
			const query = uni.createSelectorQuery().in(this)
			this.categories.forEach(c => {
				query.select('#cate-anchor-' + c.categoryId).boundingClientRect()
			})
			query.exec(rects => {
				if (!rects || !rects.length || rects[0] === null) return
				const sideTop = rects[0].top
				this.cateOffsets = rects.map(r => (r ? r.top - sideTop : 0))
			})
		},
		/** 右侧滚动时左侧分类高亮联动 */
		onGoodsScroll(e) {
			const scrollTop = e.detail.scrollTop
			let target = this.categories[0] && this.categories[0].categoryId
			for (let i = 0; i < this.cateOffsets.length; i++) {
				if (scrollTop + 20 >= this.cateOffsets[i]) {
					target = this.categories[i] && this.categories[i].categoryId
				}
			}
			if (target && target !== this.currentCateId) {
				this.currentCateId = target
			}
		},
		/** 左侧切分类 */
		switchCate(categoryId) {
			this.currentCateId = categoryId
		},
		/** 切换堂食/外卖 */
		switchDining(type) {
			this.dining = setDining(type)
			if (type === 'dine' && !this.dining.tableNo) {
				this.editTableNo()
			}
		},
		/** 手动输入桌号（堂食必绑桌号） */
		editTableNo() {
			uni.showModal({
				title: '输入桌号',
				editable: true,
				placeholderText: '如：5',
				success: (res) => {
					if (res.confirm) {
						const no = (res.content || '').trim()
						if (!no) {
							uni.showToast({ title: '桌号不能为空', icon: 'none' })
							return
						}
						this.dining = setTableNo(no)
						uni.showToast({ title: no + ' 号桌', icon: 'none' })
					}
				}
			})
		},
		/** 搜索（后端缓存内过滤） */
		async doSearch() {
			const kw = (this.keyword || '').trim()
			if (!kw) {
				// 空关键词：已在搜索结果态则退回菜单，否则提示用户先输入
				if (this.searchMode) {
					this.clearSearch()
				} else {
					uni.showToast({ title: '请输入菜品名称', icon: 'none' })
				}
				return
			}
			if (this.searching) return
			this.searching = true
			try {
				const body = await request({ url: '/api/goods/search?keyword=' + encodeURIComponent(kw), needAuth: false })
				this.searchResults = body.data || []
				this.searched = true
				this.searchMode = true
			} catch (e) {
				uni.showToast({ title: e.message || '搜索失败', icon: 'none' })
			} finally {
				this.searching = false
			}
		},
		clearSearch() {
			this.keyword = ''
			this.searchMode = false
			this.searchResults = []
			this.searched = false
		},
		/** 查看详情（售罄菜品也可查看；有规格/口味的菜品点"+"也进详情选择） */
		goDetail(goods) {
			uni.navigateTo({ url: '/pages/goods/detail?id=' + goods.id })
		},
		/**
		 * 加购按钮分流（T4）：
		 * 有规格或口味 -> 进详情弹窗选择；无 -> 直接加购（抛物线飞入动画）
		 */
		onAddTap(goods, e) {
			if (goods.hasSpec || goods.hasFlavor) {
				uni.navigateTo({ url: '/pages/goods/detail?id=' + goods.id + '&autoOpen=1' })
				return
			}
			this.addToCart(goods, e)
		},
		/** 直接加购（先确保登录态，再调后端；售罄/下架由后端二次校验拦截） */
		async addToCart(goods, e) {
			try {
				await ensureLogin()
				await request({
					url: '/api/cart/add',
					method: 'POST',
					data: { goodsId: goods.id, quantity: 1 }
				})
				uni.showToast({ title: '已加入购物车', icon: 'none' })
				this.flyToCart(e)
				this.loadCartSummary()
			} catch (err) {
				uni.showToast({ title: err.message || '加购失败', icon: 'none' })
			}
		},
		/** 抛物线飞入动画：从点击处飞向左下角购物车（纯 CSS transform 过渡） */
		flyToCart(e) {
			const sys = uni.getSystemInfoSync()
			const startX = (e && e.detail && e.detail.x) || sys.windowWidth / 2
			const startY = (e && e.detail && e.detail.y) || sys.windowHeight / 2
			const dot = {
				id: ++this.flySeq,
				x: startX - 12,
				y: startY - 12,
				tx: 24 - startX,
				ty: sys.windowHeight - 110 - startY,
				moved: false
			}
			this.flyDots.push(dot)
			setTimeout(() => {
				dot.moved = true
			}, 20)
			setTimeout(() => {
				this.flyDots = this.flyDots.filter(d => d.id !== dot.id)
			}, 700)
		},
		/** 购物车汇总（底部栏数量与合计） */
		async loadCartSummary() {
			try {
				const body = await request({ url: '/api/cart/list', needAuth: false })
				const items = body.data || []
				this.cartCount = items.filter(i => i.status === 'normal').reduce((s, i) => s + (i.quantity || 0), 0)
				this.cartAmount = items.filter(i => i.status === 'normal').reduce((s, i) => s + Number(i.subtotal || 0), 0)
			} catch (e) {
				// 未登录（游客浏览）：保持 0，加购时会先触发登录
				this.cartCount = 0
				this.cartAmount = 0
			}
		},
		/** 去购物车 */
		goCart() {
			uni.navigateTo({ url: '/pages/cart/cart' })
		},
		/** 我的订单（T6 订单中心） */
		goOrders() {
			uni.navigateTo({ url: '/pages/order/list' })
		},
		/** 我的收藏（T20 子项④） */
		goFavorites() {
			uni.navigateTo({ url: '/pages/favorite/list' })
		},
		/**
		 * 四期 T31：为你推荐。
		 * 登录用户走 /mine（ItemCF 个性化），未登录或个性化失败回退 /hot 热度榜；列表为空整块隐藏。
		 */
		async loadRecommends() {
			this.recommends = []
			if (getMember()) {
				try {
					const body = await request({ url: '/api/recommend/mine?limit=8' })
					this.recommends = body.data || []
					this.recoSource = 'mine'
				} catch (e) {
					console.warn('个性化推荐加载失败，回退热度榜:', e.message)
				}
			}
			if (!this.recommends.length) {
				try {
					const body = await request({ url: '/api/recommend/hot?limit=8', needAuth: false })
					this.recommends = body.data || []
					this.recoSource = 'hot'
				} catch (e) {
					this.recommends = []
				}
			}
		},
		/** T20 加载收藏 ID 集合（未登录静默跳过，收藏均为空心） */
		async loadFavorites() {
			if (!getMember()) {
				this.favoriteIds = []
				return
			}
			try {
				const body = await request({ url: '/api/favorite/ids' })
				this.favoriteIds = body.data || []
			} catch (e) {
				this.favoriteIds = []
			}
		},
		/** T20 收藏/取消收藏（菜单卡片收藏） */
		async onFavToggle(goods) {
			try {
				await ensureLogin()
				const body = await request({ url: '/api/favorite/toggle/' + goods.id, method: 'POST' })
				const favorited = !!(body.data && body.data.favorited)
				if (favorited) {
					if (!this.favoriteIds.includes(goods.id)) this.favoriteIds.push(goods.id)
					uni.showToast({ title: '已收藏', icon: 'none' })
				} else {
					this.favoriteIds = this.favoriteIds.filter(id => id !== goods.id)
					uni.showToast({ title: '已取消收藏', icon: 'none' })
				}
			} catch (e) {
				uni.showToast({ title: e.message || '操作失败', icon: 'none' })
			}
		},
		/** 商家信息页（T9：位置/地图/电话） */
		goShopInfo() {
			uni.navigateTo({ url: '/pages/shop/info' })
		},
		/** AI 点餐助手（二期 RAG） */
		goAiChat() {
			uni.navigateTo({ url: '/pages/ai/chat' })
		},
		/**
		 * 四期 T38：骑手配送入口显隐。
		 * 登录用户静默调 /api/rider/profile 判身份，isRider=true 才显示入口；失败/未登录静默隐藏。
		 */
		async loadRiderEntry() {
			this.riderEntryVisible = false
			if (!getMember()) return
			try {
				const body = await request({ url: '/api/rider/profile' })
				this.riderEntryVisible = !!(body.data && body.data.isRider)
			} catch (e) {
				// 静默隐藏（非骑手/接口异常都不展示入口）
			}
		},
		/** 进骑手工作台（T38） */
		goRider() {
			uni.navigateTo({ url: '/pages/rider/index' })
		},
		/** 加购按钮（购物车在 T4 上线，本任务仅提示） */
		onAddTapFallback(goods) {
			uni.showToast({ title: '购物车功能即将上线～', icon: 'none' })
		},
		/** 拨打商家电话 */
		callShop() {
			if (this.shop.phone) {
				uni.makePhoneCall({ phoneNumber: this.shop.phone }).catch(() => {})
			}
		}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	padding: 20rpx;
	padding-bottom: 160rpx;
	box-sizing: border-box;
	display: flex;
	flex-direction: column;
}

/* 加购飞入动画点（fixed 定位，transform 过渡到购物车位置） */
.fly-dot {
	position: fixed;
	z-index: 999;
	width: 44rpx;
	height: 44rpx;
	line-height: 44rpx;
	text-align: center;
	font-size: 34rpx;
	pointer-events: none;
	transition: transform 0.6s cubic-bezier(0.35, -0.4, 0.7, 1), opacity 0.6s ease-in;
}

/* ===== 品牌头图（中文 Logo + 同色线稿插画，颜色统一为 $ap-primary） ===== */
.brand-hero {
	position: relative;
	margin-bottom: 20rpx;
	overflow: hidden;
	border-radius: $ap-radius;
	background-color: $ap-card;
	display: flex;
	flex-direction: column;
	align-items: center;
	padding: 40rpx 0 0;
}
.brand-logo {
	text-align: center;
	z-index: 2;

	.brand-letters {
		display: block;
		font-family: "Songti SC", "SimSun", serif;
		font-size: 88rpx;
		line-height: 1;
		letter-spacing: 24rpx;
		font-weight: 700;
		color: $ap-primary;
	}

	.brand-word {
		display: block;
		margin-top: 16rpx;
		font-family: "Songti SC", "SimSun", serif;
		font-size: 30rpx;
		letter-spacing: 16rpx;
		color: $ap-primary;
	}
}
/* 线稿插画：SVG 线条色 #A9714B 与 Logo 主色一致，widthFix 保持比例 */
.brand-scene-img {
	display: block;
	width: 100%;
	margin-top: 8rpx;
}

/* 门店信息卡片（设计稿风格） */
.shop-card {
	padding: 28rpx;

	.shop-name-row {
		display: flex;
		align-items: center;

		.emoji { font-size: 40rpx; margin-right: 12rpx; }

		.shop-name {
			font-size: 34rpx;
			font-weight: 700;
			color: $ap-text;
		}

		.tag-status {
			margin-left: auto;
			padding: 6rpx 22rpx;
			font-size: 22rpx;
			border-radius: $ap-radius-pill;

			&.open {
				color: #FFFFFF;
				background-color: $ap-green;
			}

			&.closed {
				color: $ap-text-light;
				background-color: $ap-bg;
			}
		}
	}

	.notice {
		display: block;
		margin-top: 16rpx;
		font-size: 24rpx;
		line-height: 1.6;
		color: $ap-text-light;
		overflow: hidden;
		text-overflow: ellipsis;
		white-space: nowrap;
	}

	.divider-line {
		height: 2rpx;
		background-color: $ap-bg;
		margin: 18rpx 0;
	}

	.meta {
		display: flex;
		justify-content: space-between;
		font-size: 22rpx;
		color: $ap-text-light;
	}
}

/* 为你推荐（四期 T31：横滑卡片） */
.reco-bar {
	margin-top: 20rpx;
	padding: 24rpx 0 24rpx 24rpx;

	.reco-head {
		display: flex;
		align-items: baseline;
		padding-right: 24rpx;

		.reco-title {
			font-size: 30rpx;
			font-weight: 700;
			color: $ap-text;
		}

		.reco-sub {
			margin-left: 12rpx;
			font-size: 22rpx;
			color: $ap-text-light;
		}
	}

	.reco-scroll {
		margin-top: 20rpx;
		white-space: nowrap;
	}

	.reco-card {
		display: inline-block;
		width: 200rpx;
		margin-right: 20rpx;
		vertical-align: top;
		white-space: normal;

		.reco-img {
			width: 200rpx;
			height: 200rpx;
			border-radius: $ap-radius;
			background-color: $ap-bg;
		}

		.reco-name {
			display: block;
			margin-top: 12rpx;
			font-size: 26rpx;
			color: $ap-text;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}

		.reco-bottom {
			margin-top: 6rpx;
			display: flex;
			align-items: baseline;
			justify-content: space-between;

			.reco-price {
				font-size: 28rpx;
				font-weight: 700;
				color: $ap-primary;
			}

			.reco-reason {
				max-width: 110rpx;
				font-size: 18rpx;
				color: $ap-text-light;
				overflow: hidden;
				text-overflow: ellipsis;
				white-space: nowrap;
			}
		}
	}
}

/* 堂食/外卖切换（设计稿风格：胶囊分段） */
.dining-bar {
	margin-top: 20rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;

	.dining-switch {
		display: flex;
		background-color: $ap-card;
		border-radius: $ap-radius-pill;
		padding: 8rpx;
		box-shadow: $ap-shadow;

		.opt {
			padding: 14rpx 34rpx;
			font-size: 26rpx;
			color: $ap-text-light;
			border-radius: $ap-radius-pill;

			&.active {
				color: #FFFFFF;
				background-color: $ap-primary;
				font-weight: 700;
			}
		}
	}

	.dining-tip {
		margin-left: 16rpx;
		font-size: 22rpx;
		color: $ap-text-light;
		text-align: right;
	}
}

/* 快捷入口（设计稿风格：圆形图标 + 文字 + 箭头） */
.quick-entry {
	margin-top: 20rpx;
	padding: 20rpx 24rpx;
	display: flex;
	align-items: center;

	.entry-ico {
		width: 56rpx;
		height: 56rpx;
		border-radius: 50%;
		background-color: $ap-bg;
		display: flex;
		align-items: center;
		justify-content: center;
		font-size: 30rpx;
		margin-right: 20rpx;
	}

	.entry-label {
		font-size: 28rpx;
		font-weight: 500;
		color: $ap-text;
	}

	.entry-chev {
		margin-left: auto;
		font-size: 40rpx;
		color: $ap-primary;
	}
}

/* 搜索 */
.search-bar {
	margin-top: 20rpx;
	display: flex;
	align-items: center;

	.search-box {
		flex: 1;
		min-width: 0;
		display: flex;
		align-items: center;
		padding: 16rpx 24rpx;

		.search-icon { font-size: 28rpx; }

		.search-input {
			flex: 1;
			min-width: 0;
			margin-left: 12rpx;
			font-size: 26rpx;
			color: $ap-text;
		}

		.clear {
			padding: 0 8rpx;
			color: $ap-text-light;
			font-size: 28rpx;
		}
	}

	/* 搜索按钮（与主色一致，胶囊形，按压缩放） */
	.search-btn {
		flex-shrink: 0;
		margin-left: 16rpx;
		padding: 0 32rpx;
		height: 68rpx;
		line-height: 68rpx;
		text-align: center;
		font-size: 26rpx;
		font-weight: 700;
		color: #FFFFFF;
		background-color: $ap-primary;
		border-radius: $ap-radius-pill;
		box-shadow: $ap-shadow;
	}
}

/* 主体布局 */
.cate-chips {
	white-space: nowrap;
	margin-top: 10rpx;
	width: 100%;

	.chips-inner {
		display: inline-flex;
		gap: 16rpx;
		padding: 6rpx 4rpx;
	}

	.chip {
		flex-shrink: 0;
		padding: 12rpx 32rpx;
		font-size: 26rpx;
		color: $ap-text-light;
		background-color: $ap-card;
		border-radius: $ap-radius-pill;
		box-shadow: $ap-shadow;
		transition: all 0.18s ease;

		&.on {
			color: #FFFFFF;
			font-weight: 700;
			background-color: $ap-primary;
			box-shadow: 0 8rpx 18rpx -10rpx rgba(63, 122, 78, 0.9);
		}
	}
}

.goods-scroll {
	flex: 1;
	margin-top: 12rpx;
	height: 60vh;
}

.goods-grid {
	display: grid;
	grid-template-columns: 1fr 1fr;
	gap: 22rpx;
	padding: 4rpx 0 8rpx;
}

.cate-title {
	margin: 22rpx 4rpx 14rpx;
	font-size: 30rpx;
	font-weight: 800;
	color: $ap-deep;
	display: flex;
	align-items: center;

	&::before {
		content: '';
		width: 8rpx;
		height: 30rpx;
		border-radius: 6rpx;
		background-color: $ap-accent;
		margin-right: 12rpx;
	}
}

.empty-cate {
	padding: 32rpx;
	font-size: 24rpx;
	color: $ap-text-light;
	text-align: center;
}

/* 搜索结果 */
.search-result {
	flex: 1;
	margin-top: 16rpx;
	height: 60vh;
}

.bottom-placeholder {
	padding: 32rpx 0 60rpx;
	text-align: center;
	font-size: 22rpx;
	color: $ap-text-light;
}

/* ============================================================
   方向 A · 灶台手账 · 燕麦暖咖：顶部与菜单区微调
   ============================================================ */
.page { padding: 24rpx 24rpx 264rpx; }

.brand-hero { background-color: transparent; padding: 12rpx 8rpx 0; margin-bottom: 4rpx; }
.brand-hero .brand-logo .brand-letters { font-size: 66rpx; letter-spacing: 18rpx; }
.brand-hero .brand-logo .brand-word { font-size: 24rpx; letter-spacing: 10rpx; margin-top: 10rpx; }
.brand-hero .brand-scene-img { margin-top: 2rpx; }

/* 门店信息卡：账本抬头 + 朱砂印章 */
.shop-card { padding: 26rpx 28rpx; }
.shop-card .shop-name-row .seal {
	width: 60rpx; height: 60rpx; margin-right: 16rpx; flex-shrink: 0;
	border: 3rpx solid $ap-accent; border-radius: 12rpx;
	color: $ap-accent; font-family: $ap-serif; font-size: 32rpx; font-weight: 700;
	display: flex; align-items: center; justify-content: center; transform: rotate(-6deg);
}
.shop-card .shop-name-row .shop-name { font-family: $ap-serif; letter-spacing: 2rpx; font-size: 36rpx; }
.shop-card .divider-line { height: 0; border-top: 2rpx dotted $ap-line; background: transparent; }

/* 快捷入口：去掉卡片感，做成账本细线行 */
.quick-entry {
	margin-top: 0; padding: 22rpx 8rpx;
	background-color: transparent; box-shadow: none; border-radius: 0;
	border-bottom: 2rpx solid $ap-line;
}
.quick-entry .entry-ico { background-color: $ap-paper-2; width: 52rpx; height: 52rpx; font-size: 28rpx; }
.quick-entry .entry-label { font-family: $ap-serif; letter-spacing: 1rpx; }


.search-btn { font-family: $ap-serif; letter-spacing: 2rpx; }
.bottom-placeholder { font-family: $ap-serif; letter-spacing: 2rpx; }

</style>
