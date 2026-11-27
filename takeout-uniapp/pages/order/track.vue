<template>
	<view class="page">
		<!-- 堂食防御：无配送信息 -->
		<view v-if="loaded && track.deliveryType === 1" class="card center-card">
			<text class="em apx apx-restaurant"></text>
			<text class="tip">堂食订单无配送信息</text>
		</view>

		<!-- 加载失败/无数据 -->
		<view v-else-if="loaded && !track.orderId" class="card center-card">
			<text class="em apx apx-block"></text>
			<text class="tip">配送信息加载失败</text>
			<text class="sub">{{ loadError }}</text>
		</view>

		<template v-else>
			<!-- 状态头 -->
			<view class="head">
				<text class="status">{{ track.statusText }}</text>
				<text class="sub" v-if="track.status === 4 && track.rider">骑手 {{ track.rider.name }} 正在为您配送</text>
				<text class="sub" v-else-if="track.status === 3">商家已出餐{{ track.timeline.grabTime ? '，骑手已接单待取餐' : '，等待骑手接单' }}</text>
				<text class="sub" v-else-if="track.status === 5 && track.timeline.deliveredTime">已由骑手送达</text>
			</view>

			<!-- 地图：店铺 + 目的地 + 骑手（配送中） -->
			<view class="map-wrap" v-if="hasAnyPoint">
				<map
					class="map"
					:latitude="centerLat"
					:longitude="centerLng"
					:scale="14"
					:markers="markers"
					:include-points="includePoints"
					:enable-zoom="true"
				/>
			</view>
			<view class="warn" v-if="track.status === 4 && track.rider && !track.rider.location">
				<text class="apx apx-warning"></text> 骑手位置暂不可用（开启小程序后会在下次配送时更新）
			</view>
			<view class="warn" v-if="track.status === 4 && track.rider && track.rider.location && track.rider.location.source === 'database'">
				<text class="apx apx-warning"></text> 骑手实时位置暂未更新，展示为最近上报位置
			</view>

			<!-- 收货信息 -->
			<view class="card" v-if="track.destination">
				<text class="label">收货信息</text>
				<text class="line"><text class="apx apx-location_on"></text> {{ track.destination.addressText }}</text>
				<text class="line">{{ track.destination.contactName }} {{ track.destination.contactPhone }}</text>
			</view>

			<!-- 配送时间线 -->
			<view class="card" v-if="track.timeline">
				<text class="label">配送进度</text>
				<view class="tl-item" v-for="step in timelineSteps" :key="step.key" :class="{ done: step.time }">
					<text class="dot">{{ step.time ? '●' : '○' }}</text>
					<text class="tl-name">{{ step.name }}</text>
					<text class="tl-time">{{ step.time ? fmtTime(step.time) : '待完成' }}</text>
				</view>
			</view>
		</template>
	</view>
</template>

<script>
import { request } from '@/utils/request'

export default {
	data() {
		return {
			orderId: null,
			track: {},
			loaded: false,
			loadError: '',
			/** 5 秒轮询句柄（仅配送中刷新；onHide/onUnload 清理防泄漏） */
			pollTimer: null
		}
	},
	computed: {
		/** 至少有一个坐标点才渲染地图 */
		hasAnyPoint() {
			return !!(this.shopPoint || this.destPoint || this.riderPoint)
		},
		shopPoint() {
			const s = this.track.shop
			return s && s.longitude && s.latitude ? { latitude: Number(s.latitude), longitude: Number(s.longitude) } : null
		},
		destPoint() {
			const d = this.track.destination
			return d && d.longitude && d.latitude ? { latitude: Number(d.latitude), longitude: Number(d.longitude) } : null
		},
		riderPoint() {
			const r = this.track.rider
			const l = r && r.location
			return l && l.longitude && l.latitude ? { latitude: Number(l.latitude), longitude: Number(l.longitude) } : null
		},
		centerLat() {
			const p = this.riderPoint || this.destPoint || this.shopPoint
			return p ? p.latitude : 39.909
		},
		centerLng() {
			const p = this.riderPoint || this.destPoint || this.shopPoint
			return p ? p.longitude : 116.397
		},
		/** 地图自动缩放包含所有点 */
		includePoints() {
			const pts = []
			if (this.shopPoint) pts.push(this.shopPoint)
			if (this.destPoint) pts.push(this.destPoint)
			if (this.riderPoint) pts.push(this.riderPoint)
			return pts
		},
		/** 三个 marker（label 文字区分：店/收/骑手；iconPath 用项目 logo 保证合法性） */
		markers() {
			const list = []
			let id = 1
			if (this.shopPoint) {
				list.push({ id: id++, ...this.shopPoint, iconPath: '/static/logo.png', width: 26, height: 26,
					label: { content: '店', color: '#ffffff', bgColor: '#3F7A4E', borderRadius: 8, padding: 4, fontSize: 11, anchorX: -8, anchorY: -34 } })
			}
			if (this.destPoint) {
				list.push({ id: id++, ...this.destPoint, iconPath: '/static/logo.png', width: 26, height: 26,
					label: { content: '收', color: '#ffffff', bgColor: '#3E7A5E', borderRadius: 8, padding: 4, fontSize: 11, anchorX: -8, anchorY: -34 } })
			}
			if (this.riderPoint) {
				list.push({ id: id++, ...this.riderPoint, iconPath: '/static/logo.png', width: 30, height: 30,
					label: { content: '骑手', color: '#ffffff', bgColor: '#E2603F', borderRadius: 8, padding: 4, fontSize: 11, anchorX: -16, anchorY: -36 } })
			}
			return list
		},
		/** 时间线步骤（T37 接口字段 -> 展示序列） */
		timelineSteps() {
			const t = this.track.timeline || {}
			return [
				{ key: 'accepted', name: '商家接单', time: t.acceptedTime },
				{ key: 'ready', name: '出餐完成', time: t.readyTime },
				{ key: 'grab', name: '骑手抢单', time: t.grabTime },
				{ key: 'pickup', name: '骑手取餐', time: t.pickupTime },
				{ key: 'delivered', name: '送达', time: t.deliveredTime }
			]
		}
	},
	onLoad(options) {
		this.orderId = options && options.orderId ? Number(options.orderId) : null
	},
	onShow() {
		this.load()
		this.startPoll()
	},
	onHide() {
		this.stopPoll()
	},
	onUnload() {
		this.stopPoll()
	},
	methods: {
		async load() {
			if (!this.orderId) {
				this.loadError = '缺少订单参数'
				this.loaded = true
				return
			}
			try {
				const body = await request({ url: '/api/order/' + this.orderId + '/track' })
				this.track = body.data || {}
				this.loadError = ''
				// 已送达/取消/堂食无需持续轮询，停止定时器
				if (this.track.status !== 4) {
					this.stopPoll()
				}
			} catch (e) {
				this.loadError = e.message || '加载失败'
				this.track = {}
			}
			this.loaded = true
		},
		/** 配送中每 5 秒轮询骑手坐标与时间线（T39） */
		startPoll() {
			this.stopPoll()
			this.pollTimer = setInterval(() => {
				// 非配送中（含加载中）不轮询
				if (this.loaded && this.track.status === 4) {
					this.load()
				}
			}, 5000)
		},
		stopPoll() {
			if (this.pollTimer) {
				clearInterval(this.pollTimer)
				this.pollTimer = null
			}
		},
		fmtTime(t) {
			if (!t) return ''
			const d = new Date(t)
			const pad = (n) => (n < 10 ? '0' + n : '' + n)
			return pad(d.getHours()) + ':' + pad(d.getMinutes())
		}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	background-color: $ap-bg;
	padding: 24rpx;
	box-sizing: border-box;
}

.head {
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 28rpx 32rpx;
	margin-bottom: 24rpx;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);

	.status {
		display: block;
		font-size: 34rpx;
		font-weight: 600;
		color: $ap-text;
	}

	.sub {
		display: block;
		margin-top: 10rpx;
		font-size: 26rpx;
		color: $ap-text-light;
	}
}

.map-wrap {
	border-radius: 24rpx;
	overflow: hidden;
	margin-bottom: 24rpx;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);

	.map {
		width: 100%;
		height: 460rpx;
	}
}

.warn {
	background-color: #fff4dc;
	border-radius: 16rpx;
	padding: 16rpx 24rpx;
	margin-bottom: 24rpx;
	font-size: 24rpx;
	color: #9a6a2a;
}

.card {
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 24rpx;
	margin-bottom: 24rpx;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);
}

.center-card {
	margin-top: 120rpx;
	text-align: center;

	.em {
		display: block;
		font-size: 72rpx;
		margin-bottom: 16rpx;
	}

	.tip {
		display: block;
		font-size: 32rpx;
		font-weight: 600;
		color: $ap-text;
		margin-bottom: 12rpx;
	}

	.sub {
		display: block;
		font-size: 24rpx;
		color: $ap-text-light;
	}
}

.label {
	display: block;
	font-size: 28rpx;
	font-weight: 600;
	color: $ap-text;
	margin-bottom: 16rpx;
}

.line {
	display: block;
	font-size: 26rpx;
	color: $ap-text;
	line-height: 1.7;
}

.tl-item {
	display: flex;
	align-items: center;
	padding: 12rpx 0;

	.dot {
		width: 40rpx;
		font-size: 24rpx;
		color: #c8bbaa;
	}

	.tl-name {
		flex: 1;
		font-size: 26rpx;
		color: $ap-text-light;
	}

	.tl-time {
		font-size: 24rpx;
		color: $ap-text-light;
	}

	&.done {
		.dot {
			color: $ap-primary;
		}

		.tl-name {
			color: $ap-text;
			font-weight: 500;
		}

		.tl-time {
			color: $ap-primary;
		}
	}
}
</style>
