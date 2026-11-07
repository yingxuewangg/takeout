<template>
	<view class="page">
		<view class="card">
			<text class="em">🛵</text>
			<text class="tip">骑手配送工作台建设中（四期 T38 实现）</text>
			<text class="sub">商家绑定会员为骑手后，用该会员账号登录即可进入抢单大厅</text>
		</view>
	</view>
</template>

<script>
// 四期 T36 占位页：完整工作台（抢单大厅/进行中配送/定位上报）在 T38 实现
export default {
	data() {
		return {}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	background-color: #fff6ec;
	display: flex;
	align-items: center;
	justify-content: center;
	padding: 48rpx;
	box-sizing: border-box;
}

.card {
	text-align: center;
	background-color: #ffffff;
	border-radius: 24rpx;
	padding: 64rpx 48rpx;
	box-shadow: 0 4rpx 16rpx rgba(255, 112, 67, 0.08);
	width: 100%;

	.em {
		display: block;
		font-size: 72rpx;
		margin-bottom: 20rpx;
	}

	.tip {
		display: block;
		font-size: 30rpx;
		font-weight: 600;
		color: #4a3728;
		margin-bottom: 12rpx;
	}

	.sub {
		display: block;
		font-size: 24rpx;
		color: #a89888;
		line-height: 1.6;
	}
}
</style>
