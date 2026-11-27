<template>
	<view class="tabbar">
		<view
			v-for="(t, i) in tabs"
			:key="t.key"
			:class="['tab', active === t.key ? 'on' : '']"
			@tap="go(t)"
		>
			<view class="ico-wrap"><text class="ico apx" :class="'apx-'+t.icon"></text></view>
			<text class="label">{{ t.label }}</text>
		</view>
	</view>
</template>

<script>
export default {
	name: 'app-tabbar',
	props: {
		// 当前高亮：menu | order | me
		active: { type: String, default: 'menu' }
	},
	data() {
		return {
			tabs: [
				{ key: 'menu', label: '点单', icon: 'rice_bowl', url: '/pages/index/index' },
				{ key: 'order', label: '订单', icon: 'receipt_long', url: '/pages/order/list' },
				{ key: 'me', label: '我的', icon: 'person', url: '/pages/me/me' }
			]
		}
	},
	methods: {
		go(t) {
			if (t.key === this.active) return
			uni.reLaunch({ url: t.url })
		}
	}
}
</script>

<style lang="scss" scoped>
.tabbar {
	position: fixed;
	left: 0;
	right: 0;
	bottom: 0;
	z-index: 100;
	display: flex;
	align-items: center;
	justify-content: space-around;
	height: 108rpx;
	padding-bottom: env(safe-area-inset-bottom);
	background-color: rgba(255, 255, 255, 0.96);
	backdrop-filter: blur(12px);
	border-top-left-radius: 28rpx;
	border-top-right-radius: 28rpx;
	box-shadow: 0 -8rpx 30rpx -18rpx rgba(120, 90, 40, 0.35);

	.tab {
		flex: 1;
		display: flex;
		flex-direction: column;
		align-items: center;
		justify-content: center;
		gap: 2rpx;

		.ico-wrap {
			width: 60rpx;
			height: 44rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			border-radius: 999rpx;
			transition: background-color 0.2s ease;
		}

		.ico {
			font-size: 34rpx;
			filter: grayscale(0.35);
			opacity: 0.6;
			transition: all 0.2s ease;
		}

		.label {
			font-size: 20rpx;
			color: $ap-text-light;
			font-weight: 500;
		}

		&.on {
			.ico-wrap { background-color: $ap-green-l; }
			.ico { filter: none; opacity: 1; transform: translateY(-2rpx); }
			.label { color: $ap-primary; font-weight: 700; }
		}
	}
}
</style>
