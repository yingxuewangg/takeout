<template>
	<view class="page">
		<!-- 身份校验中 -->
		<view v-if="!checked" class="center-tip">
			<text class="em apx apx-two_wheeler"></text>
			<text>正在校验骑手身份…</text>
		</view>

		<!-- 非骑手：展示申请入口/审核状态（T40） -->
		<view v-else-if="!isRider" class="card center-card">
			<text class="em apx apx-block"></text>
			<text class="tip">您还不是骑手</text>

			<!-- 审核中 -->
			<template v-if="apply && apply.status === 0">
				<text class="sub">您的骑手申请正在审核中，请耐心等待商家审核～</text>
				<view class="pending-badge">审核中</view>
			</template>

			<!-- 已拒绝：显示原因，可重新申请 -->
			<template v-else>
				<text class="sub" v-if="apply && apply.status === 2 && apply.auditRemark">申请未通过：{{ apply.auditRemark }}，可修改后重新申请</text>
				<text class="sub" v-else-if="apply && apply.status === 2">申请未通过，可修改后重新申请</text>
				<text class="sub" v-else>填写信息提交申请，商家审核通过后即可进入配送工作台</text>

				<view class="apply-form">
					<view class="field">
						<text class="label">姓名</text>
						<input class="input" v-model="applyForm.realName" placeholder="请输入真实姓名" maxlength="32" />
					</view>
					<view class="field">
						<text class="label">电话</text>
						<input class="input" v-model="applyForm.phone" type="number" placeholder="请输入联系电话（选填）" maxlength="20" />
					</view>
					<view class="op main ap-press apply-btn" @tap="submitApply">{{ submitting ? '提交中…' : '提交申请' }}</view>
				</view>
			</template>

			<view class="op back-btn" @tap="goBack">返回</view>
		</view>

		<!-- 工作台 -->
		<view v-else>
			<!-- 骑手信息头 -->
			<view class="head">
				<view class="head-left">
					<text class="rider-name"><text class="apx apx-two_wheeler"></text> {{ rider.riderName }}</text>
					<text class="rider-state">{{ rider.accepting === 1 ? '接单中' : '已暂停接单（请联系商家开启）' }}</text>
				</view>
				<text class="report-state">{{ reportStatusText }}</text>
			</view>

			<!-- 进行中配送 -->
			<view class="section-title">进行中配送（{{ ongoing.length }}）</view>
			<view class="card" v-for="o in ongoing" :key="o.orderId">
				<view class="row1">
					<text class="status-tag" :class="o.status === 3 ? 's-ready' : 's-delivering'">{{ o.statusText }}</text>
					<text class="pay">¥{{ o.payAmount }}</text>
				</view>
				<view class="goods">{{ o.goodsSummary }}</view>
				<view class="addr">
					<text class="addr-line"><text class="apx apx-location_on"></text> {{ o.addressText || '（无地址快照）' }}</text>
					<text class="addr-line">{{ o.contactName }} {{ o.contactPhone }}</text>
				</view>
				<view class="ops">
					<view class="op phone" v-if="o.contactPhone" @tap="callUser(o)"><text class="apx apx-call"></text> 联系用户</view>
					<view class="op main ap-press" v-if="o.status === 3" @tap="pickup(o)">确认取餐</view>
					<view class="op main ap-press" v-else @tap="deliver(o)">确认送达</view>
				</view>
				<view class="report-tip" v-if="o.status === 4">实时位置上报：{{ reportStatusText }}</view>
			</view>
			<view v-if="!ongoing.length" class="empty">暂无进行中配送，可去抢单大厅看看</view>

			<!-- 抢单大厅 -->
			<view class="section-title">
				<text>抢单大厅</text>
				<text class="refresh" @tap="loadPool"><text class="apx apx-refresh"></text> 刷新</text>
			</view>
			<view class="card" v-for="p in pool" :key="p.orderId">
				<view class="row1">
					<text class="pay">¥{{ p.payAmount }}<text class="fee" v-if="Number(p.deliveryFee) > 0">（含配送费{{ p.deliveryFee }}）</text></text>
					<text class="dist" v-if="p.distanceKm != null">距店铺约 {{ p.distanceKm }}km</text>
				</view>
				<view class="goods">{{ p.goodsSummary }}</view>
				<view class="addr">
					<text class="addr-line"><text class="apx apx-location_on"></text> {{ p.addressText || '（无地址快照）' }}</text>
					<text class="addr-line">{{ p.contactName }} {{ p.contactPhone }}</text>
				</view>
				<view class="ops">
					<view class="op main ap-press" @tap="grab(p)"><text class="apx apx-bolt"></text> 抢单</view>
				</view>
			</view>
			<view v-if="!pool.length" class="empty">暂无可抢订单，商家出餐后自动进入大厅</view>
		</view>
	</view>
</template>

<script>
import { request, getMember } from '@/utils/request'

export default {
	data() {
		return {
			checked: false,
			isRider: false,
			rider: null,
			/** 最近一次骑手申请（T40：0待审核 1已通过 2已拒绝） */
			apply: null,
			/** 申请表单 */
			applyForm: { realName: '', phone: '' },
			submitting: false,
			/** 进行中配送（状态 3 待取餐 / 4 配送中） */
			ongoing: [],
			/** 抢单大厅（status=3 未分配外卖单） */
			pool: [],
			/** 10 秒定时上报句柄（onShow 启动 / onHide+onUnload 停止，防泄漏） */
			reportTimer: null,
			reportStatusText: '未在配送中',
			reportingBusy: false
		}
	},
	onShow() {
		this.loadAll()
		this.startReport()
	},
	onHide() {
		this.stopReport()
	},
	onUnload() {
		this.stopReport()
	},
	methods: {
		/** 身份分流（非骑手提示不炸）+ 刷新进行中/大厅 */
		async loadAll() {
			try {
				const body = await request({ url: '/api/rider/profile' })
				const data = body.data || {}
				this.isRider = !!data.isRider
				this.rider = data.rider || null
				this.apply = data.apply || null
			} catch (e) {
				this.isRider = false
				this.rider = null
				this.apply = null
				uni.showToast({ title: e.message || '身份校验失败', icon: 'none' })
			}
			this.checked = true
			if (this.isRider) {
				this.loadOngoing()
				this.loadPool()
			} else {
				this.prefillApply()
			}
		},
		/** 预填申请表单：优先最近一次申请，其次会员资料 */
		prefillApply() {
			const last = this.apply || {}
			const member = getMember() || {}
			if (!this.applyForm.realName && last.realName) this.applyForm.realName = last.realName
			if (!this.applyForm.phone) this.applyForm.phone = last.phone || member.phone || ''
		},
		/** 提交「申请成为骑手」（T40） */
		async submitApply() {
			if (this.submitting) return
			const realName = (this.applyForm.realName || '').trim()
			if (!realName) {
				uni.showToast({ title: '请填写姓名', icon: 'none' })
				return
			}
			this.submitting = true
			try {
				const body = await request({
					url: '/api/rider/apply',
					method: 'POST',
					data: { realName: realName, phone: (this.applyForm.phone || '').trim() }
				})
				this.apply = body.data || this.apply
				uni.showToast({ title: '申请已提交，请等待审核', icon: 'success' })
			} catch (e) {
				uni.showToast({ title: e.message || '提交失败，请稍后重试', icon: 'none' })
			} finally {
				this.submitting = false
			}
		},
		async loadOngoing() {
			try {
				const body = await request({ url: '/api/rider/orders?scope=ongoing' })
				this.ongoing = body.data || []
			} catch (e) {
				// 刷新失败不打断页面（下次 onShow / 操作后重试）
			}
		},
		async loadPool() {
			try {
				const body = await request({ url: '/api/rider/pool' })
				this.pool = body.data || []
			} catch (e) {
				uni.showToast({ title: e.message || '大厅刷新失败', icon: 'none' })
			}
		},
		/** 抢单（后端条件更新防并发；失败提示手慢） */
		grab(p) {
			uni.showModal({
				title: '抢单确认',
				content: '抢「' + (p.addressText || '该订单') + '」这一单？',
				success: async (r) => {
					if (!r.confirm) return
					try {
						await request({ url: '/api/rider/orders/' + p.orderId + '/grab', method: 'POST' })
						uni.showToast({ title: '抢单成功，请到店取餐', icon: 'success' })
					} catch (e) {
						uni.showToast({ title: e.message || '抢单失败', icon: 'none' })
					}
					this.loadOngoing()
					this.loadPool()
				}
			})
		},
		/** 确认取餐（3 -> 4，后端校验仅本人订单） */
		pickup(o) {
			uni.showModal({
				title: '取餐确认',
				content: '已从商家取到该订单的餐品？',
				success: async (r) => {
					if (!r.confirm) return
					try {
						await request({ url: '/api/rider/orders/' + o.orderId + '/pickup', method: 'POST' })
						uni.showToast({ title: '取餐成功，开始配送', icon: 'success' })
					} catch (e) {
						uni.showToast({ title: e.message || '取餐失败', icon: 'none' })
					}
					this.loadOngoing()
				}
			})
		},
		/** 确认送达（4 -> 5；送达后该单从进行中消失，位置上报自动停止） */
		deliver(o) {
			uni.showModal({
				title: '送达确认',
				content: '已将餐品送达用户？送达后位置上报停止。',
				success: async (r) => {
					if (!r.confirm) return
					try {
						await request({ url: '/api/rider/orders/' + o.orderId + '/deliver', method: 'POST' })
						uni.showToast({ title: '送达成功', icon: 'success' })
					} catch (e) {
						uni.showToast({ title: e.message || '送达失败', icon: 'none' })
					}
					this.loadOngoing()
					this.reportStatusText = '未在配送中'
				}
			})
		},
		callUser(o) {
			uni.makePhoneCall({ phoneNumber: String(o.contactPhone), fail: () => {} })
		},
		goBack() {
			uni.navigateBack({ fail: () => uni.reLaunch({ url: '/pages/index/index' }) })
		},
		/** 10 秒定时上报：仅存在配送中（status=4）订单时执行（T37 接口） */
		startReport() {
			this.stopReport()
			this.reportTimer = setInterval(() => this.tickReport(), 10000)
		},
		stopReport() {
			if (this.reportTimer) {
				clearInterval(this.reportTimer)
				this.reportTimer = null
			}
		},
		tickReport() {
			const delivering = this.ongoing.find(o => o.status === 4)
			if (!delivering || this.reportingBusy || !this.isRider) return
			this.reportingBusy = true
			uni.getLocation({
				type: 'gcj02',
				success: async (loc) => {
					try {
						await request({
							url: '/api/rider/location',
							method: 'POST',
							data: { orderId: delivering.orderId, longitude: loc.longitude, latitude: loc.latitude }
						})
						this.reportStatusText = '上报正常 ' + this.nowText()
					} catch (e) {
						this.reportStatusText = '上报失败：' + (e.message || '稍后重试')
					}
					this.reportingBusy = false
				},
				fail: () => {
					this.reportStatusText = '未获位置权限，无法上报'
					this.reportingBusy = false
				}
			})
		},
		nowText() {
			const d = new Date()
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
	padding: 24rpx 24rpx 48rpx;
	box-sizing: border-box;
}

.center-tip {
	padding: 200rpx 0;
	text-align: center;
	font-size: 28rpx;
	color: $ap-text-light;

	.em {
		display: block;
		font-size: 72rpx;
		margin-bottom: 16rpx;
	}
}

.head {
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 28rpx 32rpx;
	margin-bottom: 24rpx;
	display: flex;
	align-items: center;
	justify-content: space-between;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);

	.rider-name {
		display: block;
		font-size: 32rpx;
		font-weight: 600;
		color: $ap-text;
	}

	.rider-state {
		display: block;
		margin-top: 8rpx;
		font-size: 24rpx;
		color: $ap-text-light;
	}

	.report-state {
		font-size: 22rpx;
		color: $ap-primary;
		max-width: 260rpx;
		text-align: right;
	}
}

.section-title {
	display: flex;
	justify-content: space-between;
	align-items: center;
	margin: 24rpx 8rpx 16rpx;
	font-size: 30rpx;
	font-weight: 600;
	color: $ap-text;

	.refresh {
		font-size: 24rpx;
		font-weight: 400;
		color: #3F7A4E;
	}
}

.card {
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 24rpx;
	margin-bottom: 20rpx;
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
		line-height: 1.6;
		margin-bottom: 32rpx;
	}

	.back-btn {
		width: 320rpx;
		margin: 0 auto;
	}

	.apply-form {
		margin-bottom: 24rpx;
		text-align: left;

		.field {
			display: flex;
			align-items: center;
			background-color: #F8F4EC;
			border-radius: 16rpx;
			padding: 18rpx 24rpx;
			margin-bottom: 16rpx;

			.label {
				width: 100rpx;
				font-size: 26rpx;
				color: $ap-text;
				flex-shrink: 0;
			}

			.input {
				flex: 1;
				height: 48rpx;
				font-size: 26rpx;
				color: $ap-text;
			}
		}
	}

	.apply-btn {
		width: 100%;
		margin-top: 8rpx;
	}

	.pending-badge {
		display: inline-block;
		padding: 10rpx 36rpx;
		border-radius: 999rpx;
		background-color: #fff4dc;
		color: #9a6a2a;
		font-size: 26rpx;
		margin-bottom: 24rpx;
	}
}

.row1 {
	display: flex;
	justify-content: space-between;
	align-items: center;

	.status-tag {
		font-size: 24rpx;
		padding: 4rpx 16rpx;
		border-radius: 999rpx;

		&.s-ready {
			color: #9a6a2a;
			background-color: #fff4dc;
		}

		&.s-delivering {
			color: #3e7a5e;
			background-color: #e6f3ec;
		}
	}

	.pay {
		font-size: 30rpx;
		font-weight: 600;
		color: $ap-primary;

		.fee {
			font-size: 22rpx;
			font-weight: 400;
			color: $ap-text-light;
		}
	}

	.dist {
		font-size: 22rpx;
		color: #3F7A4E;
	}
}

.goods {
	margin-top: 14rpx;
	font-size: 26rpx;
	color: $ap-text;
	line-height: 1.5;
}

.addr {
	margin-top: 14rpx;

	.addr-line {
		display: block;
		font-size: 26rpx;
		color: $ap-text;
		line-height: 1.6;
	}
}

.ops {
	display: flex;
	justify-content: flex-end;
	align-items: center;
	margin-top: 20rpx;

	.op {
		margin-left: 24rpx;
		height: 64rpx;
		line-height: 64rpx;
		padding: 0 32rpx;
		border-radius: 999rpx;
		font-size: 26rpx;

		&.phone {
			color: #3F7A4E;
			background-color: #e8effc;
		}

		&.main {
			color: #ffffff;
			background-color: $ap-primary;
			box-shadow: 0 6rpx 16rpx rgba(176, 137, 104, 0.3);
		}
	}
}

.report-tip {
	margin-top: 12rpx;
	font-size: 22rpx;
	color: $ap-text-light;
}

.empty {
	padding: 40rpx 0 60rpx;
	text-align: center;
	font-size: 26rpx;
	color: $ap-text-light;
}
</style>
