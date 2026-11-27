<template>
	<!-- 注意：自定义事件用 open 而非 tap（避免与微信原生 tap 冒泡冲突，见历史修复 2026-09-29） -->
	<view class="goods-card" :class="{ soldout: goods.soldOut === '1' }" @tap="$emit('open', goods)">
		<view class="thumb-wrap">
			<image class="thumb" :src="goods.image || '/static/images/placeholder.png'" mode="aspectFill" />
			<!-- 左上角贴纸徽章：限量 / 售罄 -->
			<text v-if="goods.soldOut === '1'" class="sticker sticker-sold">已售罄</text>
			<text v-else-if="showLimit" :class="['sticker', lowStock ? 'sticker-hot' : 'sticker-limit']">
				{{ lowStock ? '仅剩 ' + goods.remainQty + ' 份' : '今日限量' }}
			</text>
			<!-- 右上角收藏 -->
			<view class="fav-btn ap-press" @tap.stop="$emit('fav', goods)">
				<text class="heart apx apx-favorite" :style="{ color: favorited ? '#E2603F' : '#CFC4B4' }"></text>
			</view>
		</view>
		<view class="info">
			<text class="name">{{ goods.name }}</text>
			<text class="desc">{{ goods.description || '阿婆用心制作' }}</text>
			<view class="foot">
				<view class="price-row">
					<text class="symbol">¥</text>
					<text class="price">{{ goods.price }}</text>
				</view>
				<view v-if="goods.soldOut === '1'" class="soldout-mark">售罄</view>
				<view v-else class="add-btn ap-press" @tap.stop="$emit('add', goods, $event)">
					<text class="plus">＋</text>
				</view>
			</view>
		</view>
	</view>
</template>

<script>
export default {
	name: 'goods-card',
	emits: ['open', 'add', 'fav'],
	props: {
		goods: { type: Object, default: () => ({}) },
		favorited: { type: Boolean, default: false }
	},
	computed: {
		showLimit() {
			const g = this.goods || {}
			return g.dailyLimitEnabled && g.remainQty !== null && g.remainQty !== undefined
		},
		lowStock() {
			const q = this.goods && this.goods.remainQty
			return this.showLimit && q !== null && q !== undefined && q <= 5
		}
	}
}
</script>

<style lang="scss" scoped>
/* 竖排大图卡（方向3：奶油底 + 白卡 + 圆润贴纸） */
.goods-card {
	display: flex;
	flex-direction: column;
	background-color: $ap-card;
	border-radius: $ap-radius;
	overflow: hidden;
	box-shadow: $ap-shadow;
	transition: transform 0.12s ease;

	&:active { transform: scale(0.98); }

	.thumb-wrap {
		position: relative;
		width: 100%;
		height: 300rpx;
		background-color: $ap-paper-2;

		.thumb {
			width: 100%;
			height: 300rpx;
			display: block;
		}

		.sticker {
			position: absolute;
			top: 14rpx;
			left: 14rpx;
			padding: 4rpx 16rpx;
			font-size: 20rpx;
			font-weight: 700;
			border-radius: $ap-radius-pill;
			line-height: 1.5;
		}
		.sticker-limit {
			color: #7A5A12;
			background-color: $ap-butter-l;
		}
		.sticker-hot {
			color: #FFFFFF;
			background-color: $ap-accent;
		}
		.sticker-sold {
			color: #FFFFFF;
			background-color: rgba(46, 42, 34, 0.62);
		}

		.fav-btn {
			position: absolute;
			top: 10rpx;
			right: 10rpx;
			width: 56rpx;
			height: 56rpx;
			display: flex;
			align-items: center;
			justify-content: center;
			border-radius: 50%;
			background-color: rgba(255, 255, 255, 0.82);
			box-shadow: 0 4rpx 12rpx -6rpx rgba(120, 90, 40, 0.4);

			.heart { font-size: 28rpx; line-height: 1; }
		}
	}

	.info {
		padding: 18rpx 20rpx 20rpx;
		display: flex;
		flex-direction: column;

		.name {
			font-size: 30rpx;
			font-weight: 700;
			color: $ap-text;
			line-height: 1.35;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}

		.desc {
			margin-top: 6rpx;
			font-size: 22rpx;
			color: $ap-text-light;
			overflow: hidden;
			text-overflow: ellipsis;
			white-space: nowrap;
		}

		.foot {
			margin-top: 14rpx;
			display: flex;
			align-items: center;
			justify-content: space-between;
		}

		.price-row {
			display: flex;
			align-items: baseline;
			line-height: 1;

			.symbol {
				font-size: 22rpx;
				font-weight: 700;
				color: $ap-accent;
			}
			.price {
				font-size: 40rpx;
				font-weight: 800;
				color: $ap-accent;
				letter-spacing: -1rpx;
			}
		}

		.add-btn {
			width: 60rpx;
			height: 60rpx;
			border-radius: 50%;
			background-color: $ap-primary;
			display: flex;
			align-items: center;
			justify-content: center;
			box-shadow: 0 8rpx 16rpx -8rpx rgba(63, 122, 78, 0.8);

			.plus {
				color: #FFFFFF;
				font-size: 40rpx;
				line-height: 1;
				font-weight: 600;
			}
		}

		.soldout-mark {
			padding: 8rpx 24rpx;
			font-size: 22rpx;
			color: $ap-text-light;
			background-color: $ap-paper-2;
			border-radius: $ap-radius-pill;
		}
	}

	&.soldout {
		.thumb { filter: grayscale(0.85); opacity: 0.7; }
	}
}
</style>
