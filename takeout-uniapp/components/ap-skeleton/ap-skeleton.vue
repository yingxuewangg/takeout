<template>
	<!-- 通用骨架屏：首屏/列表加载占位，替代空白与空状态闪烁（手账奶油风） -->
	<view class="ap-skeleton">
		<!-- 网格骨架（商品卡片，2 列） -->
		<view v-if="variant === 'grid'" class="sk-grid">
			<view v-for="n in count" :key="n" class="sk-gcard">
				<view class="sk-block sk-shimmer sk-gthumb"></view>
				<view class="sk-block sk-shimmer sk-gline"></view>
				<view class="sk-block sk-shimmer sk-gline short"></view>
			</view>
		</view>
		<!-- 列表骨架（整宽卡片） -->
		<view v-else class="sk-list">
			<view v-for="n in count" :key="n" class="sk-lcard">
				<view class="sk-lrow">
					<view class="sk-block sk-shimmer sk-dot"></view>
					<view class="sk-block sk-shimmer sk-line"></view>
				</view>
				<view class="sk-block sk-shimmer sk-line"></view>
				<view class="sk-block sk-shimmer sk-line short"></view>
			</view>
		</view>
	</view>
</template>

<script>
export default {
	name: 'ap-skeleton',
	props: {
		// grid=商品双列卡片；list=整宽卡片（地址/订单等）
		variant: { type: String, default: 'list' },
		// 占位卡片数量
		count: { type: Number, default: 3 }
	}
}
</script>

<style lang="scss" scoped>
.ap-skeleton {
	width: 100%;
}

/* 微光扫过动画 */
.sk-shimmer {
	background-color: $ap-line;
	background-image: linear-gradient(90deg, $ap-line 25%, $ap-paper-2 37%, $ap-line 63%);
	background-size: 400% 100%;
	animation: ap-skeleton-shimmer 1.4s ease infinite;
}
@keyframes ap-skeleton-shimmer {
	0% { background-position: 100% 50%; }
	100% { background-position: 0 50%; }
}

.sk-block {
	border-radius: 10rpx;
}

/* ===== 列表骨架 ===== */
.sk-list {
	display: flex;
	flex-direction: column;
}
.sk-lcard {
	background-color: $ap-card;
	border-radius: 24rpx;
	padding: 24rpx;
	margin-bottom: 20rpx;
	box-shadow: 0 4rpx 16rpx rgba(176, 137, 104, 0.08);
}
.sk-lrow {
	display: flex;
	align-items: center;
	margin-bottom: 20rpx;
}
.sk-dot {
	width: 64rpx;
	height: 40rpx;
	border-radius: 12rpx;
	flex-shrink: 0;
}
.sk-lrow .sk-line {
	flex: 1;
	margin-left: 18rpx;
	height: 30rpx;
}
.sk-lcard .sk-line {
	height: 26rpx;
	margin-top: 16rpx;
}
.sk-line.short {
	width: 60%;
}

/* ===== 网格骨架 ===== */
.sk-grid {
	display: grid;
	grid-template-columns: 1fr 1fr;
	gap: 22rpx;
	padding: 4rpx 0 8rpx;
}
.sk-gcard {
	background-color: $ap-card;
	border-radius: $ap-radius;
	overflow: hidden;
	box-shadow: $ap-shadow;
	padding-bottom: 22rpx;
}
.sk-gthumb {
	width: 100%;
	height: 300rpx;
	border-radius: 0;
}
.sk-gline {
	height: 26rpx;
	margin: 18rpx 20rpx 0;
}
.sk-gline.short {
	width: 55%;
}
</style>
