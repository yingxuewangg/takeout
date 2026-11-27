/**
 * 腾讯位置服务辅助（四期 T35 地址选点；T39 骑手追踪页复用坐标常量）。
 * 设计说明：
 * - key 从后端 GET /api/map/config 获取（服务端配置 takeout.qqmap.key / 环境变量
 *   TENCENT_MAP_KEY，不硬编码进前端仓库），本会话缓存一次；后端未配置时请求报错，
 *   由调用方优雅降级（提示手动填写）。
 * - 不引入官方 qqmap-wx-jssdk（约 150KB，本项目只用到「逆地理编码」一个接口），
 *   直接调用腾讯位置服务 WebService API：https://apis.map.qq.com/ws/geocoder/v1/
 *   （key 需在 lbs.qq.com 控制台勾选 WebServiceAPI 权限）。
 * - 真机/正式环境需在小程序后台把 apis.map.qq.com 配置为 request 合法域名；
 *   开发者工具本地调试已勾选「不校验合法域名」即可直连。
 */
import { request } from '@/utils/request'

let cachedKey = null

/** 获取腾讯地图 key（后端下发，成功后本会话缓存） */
export async function getMapKey() {
	if (cachedKey) return cachedKey
	const body = await request({ url: '/api/map/config' })
	cachedKey = body.key || ''
	return cachedKey
}

/**
 * 坐标 -> 省市区 + 推荐详址（GCJ-02）。
 * @returns {Promise<{province, city, district, detail}>}
 */
export function reverseGeocode(key, latitude, longitude) {
	return new Promise((resolve, reject) => {
		uni.request({
			url: 'https://apis.map.qq.com/ws/geocoder/v1/?location=' + latitude + ',' + longitude + '&key=' + key,
			method: 'GET',
			success: (res) => {
				const body = res.data
				if (res.statusCode === 200 && body && body.status === 0 && body.result) {
					const comp = body.result.address_component || {}
					const fmt = body.result.formatted_addresses || {}
					// 推荐详址（已去省市区前缀）优先；缺省时从完整地址串手动剥前缀
					let detail = fmt.recommend || fmt.rough || ''
					if (!detail) {
						detail = body.result.address || ''
						for (const p of [comp.province, comp.city, comp.district]) {
							if (p && detail.startsWith(p)) {
								detail = detail.slice(p.length)
							}
						}
					}
					resolve({
						province: comp.province || '',
						city: comp.city || '',
						district: comp.district || '',
						detail: detail
					})
				} else {
					reject(new Error((body && body.message) || '地址解析失败'))
				}
			},
			fail: () => reject(new Error('地址解析请求失败'))
		})
	})
}

/**
 * 打开微信地图选点页（POI 搜索 + 地图选点）。
 * - 取消选点：reject 的 Error.cancelled=true，调用方可静默忽略
 * - 页面需在 manifest.json 的 mp-weixin 节点声明 requiredPrivateInfos: ["chooseLocation"]
 * @returns {Promise<{name, address, latitude, longitude}>}
 */
export function chooseLocation() {
	return new Promise((resolve, reject) => {
		uni.chooseLocation({
			success: resolve,
			fail: (e) => {
				const msg = (e && e.errMsg) || ''
				const cancelled = msg.indexOf('cancel') >= 0
				const err = new Error(cancelled ? '已取消选点' : (msg || '选点失败'))
				err.cancelled = cancelled
				reject(err)
			}
		})
	})
}
