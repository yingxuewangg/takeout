<template>
	<view class="page">
		<!-- 用户卡 -->
		<view class="user-card">
			<view class="avatar">
				<image v-if="member && member.avatar" :src="member.avatar" mode="aspectFill" class="avatar-img" />
				<text v-else class="avatar-emoji apx apx-person"></text>
			</view>
			<view class="user-info">
				<text class="nick">{{ member && member.nickname ? member.nickname : '阿婆的客人' }}</text>
				<text class="sub">{{ member && member.phone ? maskPhone(member.phone) : '登录后可同步订单与收藏' }}</text>
			</view>
			<view class="login-btn ap-press" @tap="doLogin">{{ logged ? '刷新资料' : '微信登录' }}</view>
		</view>

		<!-- 快捷入口 -->
		<view class="quick-grid">
			<view v-for="q in quicks" :key="q.label" class="quick ap-press" @tap="go(q.url)">
				<view class="q-ico" :style="{ backgroundColor: q.bg }"><text class="apx" :class="'apx-'+q.icon"></text></view>
				<text class="q-label">{{ q.label }}</text>
			</view>
		</view>

		<!-- 功能列表 -->
		<view class="cell-card">
			<view v-for="(c, i) in cells" :key="c.label" :class="['cell', i === cells.length - 1 ? 'last' : '']" @tap="go(c.url)">
				<text class="c-ico apx" :class="'apx-'+c.icon"></text>
				<text class="c-label">{{ c.label }}</text>
				<text class="c-arrow">›</text>
			</view>
		</view>

		<view class="brand-foot">
			<text class="foot-logo">阿婆干饭社</text>
			<text class="foot-tip">— 好好吃饭，日子就香 —</text>
		</view>

		<!-- 底部 tabbar -->
		<app-tabbar active="me" />
	</view>
</template>

<script>
import { getMember, getToken, ensureLogin } from '@/utils/request'

export default {
	data() {
		return {
			member: null,
			logged: false,
			quicks: [
				{ label: '我的订单', icon: 'receipt_long', bg: '#EAF3E6', url: '/pages/order/list' },
				{ label: '我的收藏', icon: 'favorite', bg: '#FDEBE4', url: '/pages/favorite/list' },
				{ label: '收货地址', icon: 'location_on', bg: '#FDF2D8', url: '/pages/address/list' },
				{ label: '问问阿婆', icon: 'soup_kitchen', bg: '#EAF3E6', url: '/pages/ai/chat' },
				{ label: '配送工作台', icon: 'two_wheeler', bg: '#FDF2D8', url: '/pages/rider/index' },
				{ label: '商家信息', icon: 'storefront', bg: '#FDEBE4', url: '/pages/shop/info' }
			],
			cells: [
				{ label: '我的地址管理', icon: 'mail', url: '/pages/address/list' },
				{ label: '关于阿婆干饭社', icon: 'rice_bowl', url: '/pages/shop/info' }
			]
		}
	},
	onShow() {
		this.member = getMember()
		this.logged = !!getToken()
	},
	methods: {
		maskPhone(p) {
			if (!p || p.length < 7) return p || ''
			return p.slice(0, 3) + '****' + p.slice(-4)
		},
		go(url) {
			uni.navigateTo({ url })
		},
		doLogin() {
			uni.showLoading({ title: '登录中...' })
			ensureLogin(true).then(m => {
				this.member = m || getMember()
				this.logged = true
				uni.hideLoading()
				uni.showToast({ title: '已登录', icon: 'success' })
			}).catch(() => {
				uni.hideLoading()
				uni.showToast({ title: '登录失败，请稍后再试', icon: 'none' })
			})
		}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	padding: 24rpx 28rpx 180rpx;
	box-sizing: border-box;
}

/* 用户卡：绿色渐变奶油卡 */
.user-card {
	display: flex;
	align-items: center;
	padding: 34rpx 28rpx;
	border-radius: $ap-radius;
	background: linear-gradient(135deg, #EAF3E6 0%, #FDF2D8 100%);
	box-shadow: $ap-shadow;

	.avatar {
		width: 108rpx;
		height: 108rpx;
		border-radius: 50%;
		background-color: #FFFFFF;
		display: flex;
		align-items: center;
		justify-content: center;
		overflow: hidden;
		flex-shrink: 0;
		box-shadow: 0 8rpx 18rpx -10rpx rgba(63, 122, 78, 0.6);

		.avatar-img { width: 108rpx; height: 108rpx; }
		.avatar-emoji { font-size: 58rpx; }
	}

	.user-info {
		flex: 1;
		min-width: 0;
		margin-left: 22rpx;
		display: flex;
		flex-direction: column;

		.nick { font-size: 34rpx; font-weight: 800; color: $ap-deep; }
		.sub { margin-top: 8rpx; font-size: 23rpx; color: #7C8A72; }
	}

	.login-btn {
		flex-shrink: 0;
		padding: 14rpx 26rpx;
		font-size: 24rpx;
		font-weight: 700;
		color: #FFFFFF;
		background-color: $ap-primary;
		border-radius: $ap-radius-pill;
		box-shadow: 0 10rpx 20rpx -12rpx rgba(63, 122, 78, 0.9);
	}
}

/* 快捷入口 3 列 */
.quick-grid {
	margin-top: 24rpx;
	display: grid;
	grid-template-columns: repeat(3, 1fr);
	gap: 18rpx;

	.quick {
		display: flex;
		flex-direction: column;
		align-items: center;
		padding: 28rpx 8rpx 22rpx;
		background-color: $ap-card;
		border-radius: $ap-radius;
		box-shadow: $ap-shadow;

		.q-ico {
			width: 84rpx;
			height: 84rpx;
			border-radius: 50%;
			display: flex;
			align-items: center;
			justify-content: center;
			font-size: 42rpx;
		}
		.q-label { margin-top: 14rpx; font-size: 24rpx; color: $ap-text; font-weight: 600; }
	}
}

/* 功能列表卡 */
.cell-card {
	margin-top: 24rpx;
	background-color: $ap-card;
	border-radius: $ap-radius;
	box-shadow: $ap-shadow;
	padding: 6rpx 28rpx;

	.cell {
		display: flex;
		align-items: center;
		padding: 30rpx 0;
		border-bottom: 2rpx solid $ap-line;

		&.last { border-bottom: none; }
		.c-ico { font-size: 34rpx; margin-right: 20rpx; }
		.c-label { flex: 1; font-size: 28rpx; color: $ap-text; }
		.c-arrow { font-size: 38rpx; color: $ap-text-light; line-height: 1; }
	}
}

.brand-foot {
	margin-top: 60rpx;
	display: flex;
	flex-direction: column;
	align-items: center;

	.foot-logo { font-size: 30rpx; font-weight: 800; color: $ap-secondary; letter-spacing: 4rpx; }
	.foot-tip { margin-top: 10rpx; font-size: 22rpx; color: $ap-text-light; }
}
</style>
