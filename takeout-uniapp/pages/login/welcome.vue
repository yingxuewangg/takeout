<template>
	<view class="page">
		<!-- 品牌头图 -->
		<view class="brand">
			<view class="logo-line1">阿 婆</view>
			<view class="logo-line2">干饭社</view>
			<view class="slogan">好好吃饭，日子就香</view>
		</view>

		<!-- 微信头像昵称确认卡 -->
		<view class="flex-mid">
			<view class="card">
				<view class="avatar-wrap">
					<!-- #ifdef MP-WEIXIN -->
					<button class="avatar-btn" open-type="chooseAvatar" @chooseavatar="onChooseAvatar">
						<image v-if="avatar" :src="avatar" class="avatar-img" mode="aspectFill" />
						<view v-else class="avatar-ph"><text class="apx apx-person"></text></view>
					</button>
					<!-- #endif -->
					<!-- #ifndef MP-WEIXIN -->
					<view class="avatar-btn">
						<image v-if="avatar" :src="avatar" class="avatar-img" mode="aspectFill" />
						<view v-else class="avatar-ph"><text class="apx apx-person"></text></view>
					</view>
					<!-- #endif -->
					<view class="check"><text class="apx apx-check"></text></view>
				</view>

				<!-- #ifdef MP-WEIXIN -->
				<input class="nick" type="nickname" :value="nickname" @input="onNickInput" @blur="onNickInput" placeholder="填写微信昵称" placeholder-class="nick-ph" />
				<!-- #endif -->
				<!-- #ifndef MP-WEIXIN -->
				<input class="nick" type="text" :value="nickname" @input="onNickInput" placeholder="填写昵称" placeholder-class="nick-ph" />
				<!-- #endif -->

				<view class="hint">这是你的微信头像和昵称<text class="br"></text>用它登录，订单和收藏都不会丢</view>

				<view class="btn" :class="{ loading: step === 'loading' }" @tap="doLogin">
					<view v-if="step === 'loading'" class="spinner"></view>
					<text>{{ step === 'loading' ? '正在识别微信身份…' : '微信一键登录' }}</text>
				</view>

				<view class="agree">登录即同意 <text class="lk" @tap="openDoc">《用户协议》</text> 与 <text class="lk" @tap="openDoc">《隐私政策》</text></view>
			</view>
		</view>

		<!-- 游客可继续浏览 -->
		<view class="skip" @tap="skip">先随便逛逛</view>
		<view class="foot">阿婆干饭社 · 单店家常菜</view>
	</view>
</template>

<script>
import { getMember, getToken, ensureLogin, updateProfile } from '@/utils/request'
import { uploadImage } from '@/utils/upload'

export default {
	data() {
		return {
			step: 'welcome',
			nickname: '',
			avatar: '',
			avatarChanged: false,
			member: null
		}
	},
	onLoad() {
		this.init()
	},
	methods: {
		async init() {
			try {
				const m = await ensureLogin()
				this.member = m || getMember()
			} catch (e) {
				this.member = getMember()
			}
			const mem = this.member || {}
			this.nickname = mem.nickname || ''
			this.avatar = mem.avatar || ''
		},
		onChooseAvatar(e) {
			const url = (e && e.detail && e.detail.avatarUrl) || ''
			if (url) {
				this.avatar = url
				this.avatarChanged = true
			}
		},
		onNickInput(e) {
			this.nickname = (e && e.detail && e.detail.value !== undefined) ? e.detail.value : this.nickname
		},
		async doLogin() {
			if (this.step === 'loading') return
			const name = (this.nickname || '').trim()
			if (!name) {
				uni.showToast({ title: '先填个昵称吧', icon: 'none' })
				return
			}
			this.step = 'loading'
			try {
				if (!getToken()) {
					await ensureLogin()
				}
				// 用户新选了微信头像：先上传拿到相对路径，再随资料一起入库
				let relAvatar = ''
				if (this.avatarChanged && this.avatar) {
					relAvatar = await uploadImage(this.avatar)
				}
				const payload = { nickname: name }
				if (relAvatar) payload.avatar = relAvatar
				await updateProfile(payload)
				setTimeout(() => {
					this.finish()
				}, 500)
			} catch (err) {
				this.step = 'welcome'
				uni.showToast({ title: (err && err.message) || '登录失败，请稍后重试', icon: 'none' })
			}
		},
		finish() {
			uni.setStorageSync('takeout_profile_confirmed', '1')
			uni.reLaunch({ url: '/pages/index/index' })
		},
		skip() {
			uni.setStorageSync('takeout_profile_confirmed', '1')
			uni.reLaunch({ url: '/pages/index/index' })
		},
		openDoc() {
			uni.showToast({ title: '协议内容可联系门店查看', icon: 'none' })
		}
	}
}
</script>

<style lang="scss" scoped>
.page {
	min-height: 100vh;
	box-sizing: border-box;
	padding: 0 48rpx 40rpx;
	display: flex;
	flex-direction: column;
	align-items: center;
	background-color: $ap-bg;
}

.brand {
	flex: 0 0 auto;
	padding-top: 150rpx;
	text-align: center;

	.logo-line1 {
		font-family: "Songti SC", "SimSun", serif;
		font-size: 72rpx;
		font-weight: 700;
		line-height: 1.1;
		letter-spacing: 16rpx;
		color: $ap-deep;
	}
	.logo-line2 {
		font-family: "Songti SC", "SimSun", serif;
		margin-top: 8rpx;
		font-size: 40rpx;
		letter-spacing: 24rpx;
		color: $ap-deep;
	}
	.slogan {
		margin-top: 24rpx;
		font-size: 26rpx;
		letter-spacing: 3rpx;
		color: $ap-accent;
	}
}

.flex-mid {
	flex: 1;
	width: 100%;
	display: flex;
	align-items: center;
	padding: 40rpx 0;
}

.card {
	width: 100%;
	box-sizing: border-box;
	padding: 56rpx 44rpx 44rpx;
	text-align: center;
	background-color: $ap-card;
	border-radius: 44rpx;
	box-shadow: $ap-shadow-deep;
}

.avatar-wrap {
	position: relative;
	display: inline-block;
	line-height: 1;
}

.avatar-btn {
	width: 156rpx;
	height: 156rpx;
	padding: 0;
	margin: 0;
	border: none;
	background: transparent;
	border-radius: 50%;
	overflow: visible;
	box-shadow: 0 0 0 6rpx #FFFFFF, 0 12rpx 24rpx -10rpx rgba(63, 122, 78, 0.55);

	&::after { border: none; }
}

.avatar-img {
	display: block;
	width: 156rpx;
	height: 156rpx;
	border-radius: 50%;
}

.avatar-ph {
	width: 156rpx;
	height: 156rpx;
	border-radius: 50%;
	background-color: #DEDEDE;
	display: flex;
	align-items: center;
	justify-content: center;

	.apx { font-size: 84rpx; color: #FFFFFF; }
}

.check {
	position: absolute;
	right: -2rpx;
	bottom: -2rpx;
	width: 48rpx;
	height: 48rpx;
	border-radius: 50%;
	background-color: $ap-primary;
	border: 4rpx solid #FFFFFF;
	display: flex;
	align-items: center;
	justify-content: center;

	.apx { font-size: 26rpx; color: #FFFFFF; }
}

.nick {
	margin-top: 28rpx;
	width: 100%;
	height: 64rpx;
	line-height: 64rpx;
	text-align: center;
	font-size: 38rpx;
	font-weight: 800;
	color: $ap-deep;
	background: transparent;
}
.nick-ph { color: $ap-text-light; font-weight: 400; font-size: 32rpx; }

.hint {
	margin-top: 14rpx;
	font-size: 24rpx;
	line-height: 1.7;
	color: $ap-text-light;

	.br { display: block; }
}

.btn {
	margin-top: 40rpx;
	width: 100%;
	height: 96rpx;
	border-radius: $ap-radius-pill;
	background-color: $ap-primary;
	display: flex;
	align-items: center;
	justify-content: center;
	font-size: 30rpx;
	font-weight: 700;
	color: #FFFFFF;
	box-shadow: 0 14rpx 30rpx -16rpx rgba(63, 122, 78, 0.9);

	&.loading { opacity: 0.92; }
}

.spinner {
	width: 32rpx;
	height: 32rpx;
	margin-right: 14rpx;
	border: 4rpx solid rgba(255, 255, 255, 0.45);
	border-top-color: #FFFFFF;
	border-radius: 50%;
	animation: apWspin 0.8s linear infinite;
}

@keyframes apWspin {
	to { transform: rotate(360deg); }
}

.agree {
	margin-top: 24rpx;
	font-size: 21rpx;
	color: $ap-text-light;

	.lk { color: $ap-primary; }
}

.skip {
	flex: 0 0 auto;
	margin-bottom: 14rpx;
	padding: 10rpx 20rpx;
	font-size: 24rpx;
	color: $ap-text-light;
}

.foot {
	flex: 0 0 auto;
	font-size: 22rpx;
	color: $ap-text-light;
	text-align: center;
	padding-bottom: 18rpx;
}
</style>
