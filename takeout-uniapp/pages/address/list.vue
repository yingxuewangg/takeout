<template>
	<view class="page">
		<scroll-view scroll-y class="list">
			<!-- 加载骨架屏：数据返回前占位，避免空白/空状态误闪 -->
			<view v-if="loading && !addressList.length" class="addr-skeleton">
				<ap-skeleton variant="list" :count="4" />
			</view>
			<view v-for="a in addressList" :key="a.id" class="addr-card">
				<view class="addr-main" @tap="chooseAndBack(a)">
					<view class="addr-line1">
						<text class="addr-name">{{ a.contactName }}</text>
						<text class="addr-phone">{{ a.contactPhone }}</text>
						<text v-if="a.isDefault === 1" class="default-tag">默认</text>
					</view>
					<text class="addr-detail">{{ addressFull(a) }}</text>
				</view>
				<view class="addr-ops">
					<text v-if="a.isDefault !== 1" class="op" @tap="setDefault(a)">设为默认</text>
					<text class="op" @tap="openForm(a)">编辑</text>
					<text class="op danger" @tap="removeAddress(a)">删除</text>
				</view>
			</view>
			<view v-if="!loading && !addressList.length" class="ap-empty">
				<text class="em apx apx-home"></text>
				还没有收货地址，点下方按钮新增
			</view>
		</scroll-view>

		<view class="foot">
			<view class="add-btn ap-press" @tap="openForm()">＋ 新增地址</view>
		</view>

		<!-- 新增/编辑地址弹层 -->
		<wd-popup v-model="showForm" position="bottom" :safe-area-inset-bottom="true">
			<view class="address-form">
				<view class="form-head">
					<text class="form-title">{{ form.id ? '编辑地址' : '新增地址' }}</text>
					<text class="close apx apx-close" @tap="showForm = false"></text>
				</view>
				<view class="form-body">
					<view class="form-row">
						<text class="label">联系人</text>
						<input class="input" v-model="form.contactName" placeholder="收货人姓名" maxlength="32" />
					</view>
					<view class="form-row">
						<text class="label">手机号</text>
						<input class="input" v-model="form.contactPhone" placeholder="11位手机号" type="number" maxlength="11" />
					</view>
					<view class="form-row region-row">
						<text class="label">所在地区</text>
						<view class="region-inputs">
							<input class="input region" v-model="form.province" placeholder="省" />
							<input class="input region" v-model="form.city" placeholder="市" />
							<input class="input region" v-model="form.district" placeholder="区" />
						</view>
					</view>
					<view class="form-row map-row">
						<text class="label">地图选点</text>
						<view class="map-pick">
							<view class="pick-btn ap-press" @tap="pickOnMap"><text class="apx apx-location_on"></text> 在地图上选点（自动填充地址）</view>
							<map
								v-if="form.longitude && form.latitude"
								class="map-preview"
								:latitude="Number(form.latitude)"
								:longitude="Number(form.longitude)"
								:markers="previewMarkers"
								:scale="16"
								:enable-zoom="false"
								:enable-scroll="false"
							/>
						</view>
					</view>
					<view class="form-row">
						<text class="label">详细地址</text>
						<input class="input" v-model="form.detail" placeholder="街道、楼栋、门牌号" maxlength="255" />
					</view>
					<view class="form-row">
						<text class="label">设为默认</text>
						<switch :checked="form.isDefault === 1" color="#3F7A4E" @change="form.isDefault = $event.detail.value ? 1 : 0" />
					</view>
				</view>
				<view class="foot">
					<view class="add-btn ap-press" @tap="saveForm">保存</view>
				</view>
			</view>
		</wd-popup>
	</view>
</template>

<script>
import { request } from '@/utils/request'
import { getMapKey, reverseGeocode, chooseLocation } from '@/utils/qqmap'

export default {
	data() {
		return {
			addressList: [],
			loading: true,
			showForm: false,
			form: {}
		}
	},
	computed: {
		/** 已选点时的小地图预览 marker（iconPath 用项目 logo，微信 map 组件必填） */
		previewMarkers() {
			if (!this.form.longitude || !this.form.latitude) return []
			return [{
				id: 1,
				latitude: Number(this.form.latitude),
				longitude: Number(this.form.longitude),
				iconPath: '/static/logo.png',
				width: 24,
				height: 24
			}]
		}
	},
	watch: {
		// 手动改文字地址后，原选点坐标不再可信，清空（重新选点或保存无坐标，均可）
		'form.province': 'onManualEdit',
		'form.city': 'onManualEdit',
		'form.district': 'onManualEdit',
		'form.detail': 'onManualEdit'
	},
	onShow() {
		this.loadList()
	},
	methods: {
		onManualEdit() {
			this.form.longitude = null
			this.form.latitude = null
		},
		/**
		 * 地图选点（四期 T35）：chooseLocation 取坐标 -> 逆解析回填省市区/详址 -> 存坐标。
		 * 逆解析失败降级：把选点页返回的完整地址串填入详址（坐标仍保存，骑手追踪可用）。
		 * 后端未配置 key（/api/map/config 报错）时提示手动填写，选点按钮即优雅降级。
		 */
		async pickOnMap() {
			// 选点（wx.chooseLocation）本身免费且无需 key；仅"坐标转省市区"的逆解析需要腾讯位置服务 key。
			// 未配置 key 时不再阻断选点：照常选点，把完整地址填入详址，省市区由用户补充。
			let key = ''
			try {
				key = await getMapKey()
			} catch (e) {
				key = ''
			}
			try {
				const loc = await chooseLocation()
				if (key) {
					try {
						const g = await reverseGeocode(key, loc.latitude, loc.longitude)
						this.form.province = g.province
						this.form.city = g.city
						this.form.district = g.district
						this.form.detail = g.detail
					} catch (e) {
						this.form.detail = [loc.address, loc.name].filter(Boolean).join(' ')
					}
				} else {
					// 无 key：直接使用选点返回的完整地址，提示补充省市区
					this.form.detail = [loc.address, loc.name].filter(Boolean).join(' ')
					uni.showToast({ title: '已填入地址，请补充省/市/区', icon: 'none' })
				}
				// 文字填完再写坐标（上面 watch 会清坐标，最终以此为准）
				this.form.longitude = loc.longitude
				this.form.latitude = loc.latitude
			} catch (e) {
				if (e.cancelled) return
				uni.showToast({ title: e.message || '选点失败，可手动填写', icon: 'none' })
			}
		},
		async loadList() {
			this.loading = true
			try {
				const body = await request({ url: '/api/address/list' })
				this.addressList = body.data || []
			} catch (e) {
				uni.showToast({ title: e.message || '地址加载失败', icon: 'none' })
			} finally {
				this.loading = false
			}
		},
		addressFull(a) {
			return [a.province, a.city, a.district, a.detail].filter(Boolean).join('')
		},
		/** 从结算页「管理地址」进入时，点地址直接回选 */
		chooseAndBack(a) {
			const pages = getCurrentPages()
			if (pages.length > 1 && pages[pages.length - 2].route === 'pages/checkout/checkout') {
				const eventChannel = this.getOpenerEventChannel && this.getOpenerEventChannel()
				if (eventChannel && eventChannel.emit) {
					eventChannel.emit('pickAddress', a)
				}
				uni.navigateBack()
			}
		},
		openForm(address) {
			this.form = address
				? { ...address }
				: { contactName: '', contactPhone: '', province: '', city: '', district: '', detail: '', longitude: null, latitude: null, isDefault: 0 }
			this.showForm = true
		},
		async saveForm() {
			const f = this.form
			if (!f.contactName || !f.contactPhone || !f.detail) {
				uni.showToast({ title: '请填写联系人/手机号/详细地址', icon: 'none' })
				return
			}
			try {
				if (f.id) {
					await request({ url: '/api/address', method: 'PUT', data: f })
				} else {
					await request({ url: '/api/address', method: 'POST', data: f })
				}
				this.showForm = false
				await this.loadList()
			} catch (e) {
				uni.showToast({ title: e.message || '保存失败', icon: 'none' })
			}
		},
		async setDefault(a) {
			try {
				await request({ url: '/api/address/default/' + a.id, method: 'PUT' })
				await this.loadList()
			} catch (e) {
				uni.showToast({ title: e.message || '设置失败', icon: 'none' })
			}
		},
		removeAddress(a) {
			uni.showModal({
				title: '提示',
				content: '删除该地址？',
				success: async (res) => {
					if (!res.confirm) return
					try {
						await request({ url: '/api/address/' + a.id, method: 'DELETE' })
						await this.loadList()
					} catch (e) {
						uni.showToast({ title: e.message || '删除失败', icon: 'none' })
					}
				}
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	background-color: $ap-bg;
	display: flex;
	flex-direction: column;
	padding: 24rpx 24rpx 160rpx;
	box-sizing: border-box;
}

.list {
	flex: 1;
}

.addr-card {
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 24rpx;
	margin-bottom: 20rpx;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);
}

.addr-line1 {
	display: flex;
	align-items: center;

	.addr-name {
		font-size: 30rpx;
		font-weight: 600;
		color: $ap-text;
	}

	.addr-phone {
		margin-left: 16rpx;
		font-size: 26rpx;
		color: $ap-text-light;
	}

	.default-tag {
		margin-left: 16rpx;
		font-size: 20rpx;
		color: $ap-primary;
		border: 1rpx solid $ap-primary;
		border-radius: 999rpx;
		padding: 2rpx 12rpx;
	}
}

.addr-detail {
	display: block;
	margin-top: 10rpx;
	font-size: 26rpx;
	color: $ap-text;
	line-height: 1.5;
}

.addr-ops {
	display: flex;
	justify-content: flex-end;
	margin-top: 16rpx;

	.op {
		margin-left: 32rpx;
		font-size: 26rpx;
		color: $ap-text-light;
	}

	.op.danger {
		color: $ap-accent;
	}
}

.ap-empty {
	padding: 120rpx 0;
	text-align: center;
	font-size: 26rpx;
	color: $ap-text-light;

	.em {
		display: block;
		font-size: 64rpx;
		margin-bottom: 16rpx;
	}
}

.foot {
	position: fixed;
	left: 24rpx;
	right: 24rpx;
	bottom: 32rpx;

	.add-btn {
		height: 88rpx;
		line-height: 88rpx;
		text-align: center;
		border-radius: 999rpx;
		color: #ffffff;
		font-size: 30rpx;
		font-weight: 600;
		background-color: $ap-primary;
		box-shadow: 0 8rpx 20rpx rgba(176, 137, 104, 0.3);
	}
}

.address-form {
	background-color: #ffffff;
	border-radius: 32rpx 32rpx 0 0;
	padding: 32rpx 32rpx calc(32rpx + env(safe-area-inset-bottom));

	.form-head {
		display: flex;
		justify-content: space-between;
		align-items: center;

		.form-title {
			font-size: 32rpx;
			font-weight: 600;
			color: $ap-text;
		}

		.close {
			font-size: 32rpx;
			color: $ap-text-light;
			padding: 8rpx;
		}
	}

	.form-body {
		margin-top: 24rpx;
	}

	.form-row {
		display: flex;
		align-items: center;
		margin-bottom: 24rpx;

		.label {
			width: 160rpx;
			font-size: 28rpx;
			color: $ap-text;
			flex-shrink: 0;
		}

		.input {
			flex: 1;
			height: 72rpx;
			padding: 0 20rpx;
			border-radius: 16rpx;
			background-color: $ap-bg;
			font-size: 28rpx;
			color: $ap-text;
		}

		.region-inputs {
			flex: 1;
			display: flex;
			gap: 12rpx;

			.region {
				flex: 1;
				height: 72rpx;
				padding: 0 12rpx;
				border-radius: 16rpx;
				background-color: $ap-bg;
				font-size: 28rpx;
				color: $ap-text;
				text-align: center;
			}
		}

		// 地图选点行（T35）：按钮 + 已选点小地图预览
		.map-row {
			align-items: flex-start;

			.map-pick {
				flex: 1;
			}

			.pick-btn {
				height: 72rpx;
				line-height: 72rpx;
				text-align: center;
				border-radius: 16rpx;
				background-color: $ap-bg;
				border: 1rpx dashed $ap-primary;
				font-size: 28rpx;
				color: $ap-primary;
			}

			.map-preview {
				margin-top: 16rpx;
				width: 100%;
				height: 240rpx;
				border-radius: 16rpx;
			}
		}
	}
}
</style>
