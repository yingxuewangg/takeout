<template>
   <div class="app-container takeout-page">
      <el-tabs v-model="activeTab" @tab-change="handleTabChange">
         <!-- ===================== 骑手列表 ===================== -->
         <el-tab-pane label="骑手列表" name="riders">
            <el-row :gutter="10" class="takeout-toolbar">
               <el-col :span="1.5">
                  <el-button type="primary" plain icon="Plus" @click="openAdd" v-hasPermi="['merchant:rider:add']">新增绑定</el-button>
               </el-col>
               <el-col :span="1.5">
                  <el-button type="info" plain icon="Refresh" @click="getList">刷新</el-button>
               </el-col>
               <el-col :span="6" :offset="12">
                  <el-input v-model="keyword" placeholder="骑手姓名 / 电话 / 会员ID" clearable @keyup.enter="getList" @clear="getList">
                     <template #append>
                        <el-button icon="Search" @click="getList" />
                     </template>
                  </el-input>
               </el-col>
               <right-toolbar :showSearch="false" @queryTable="getList"></right-toolbar>
            </el-row>

            <el-alert
               title="骑手身份来自小程序登录会员。会员在小程序「配送工作台」提交申请后，可在「申请审核」页一键通过；也可在此手动绑定（需会员ID）。暂停接单后骑手不再进入抢单大厅，手上进行中的配送仍可完成。"
               type="info"
               :closable="false"
               style="margin-bottom: 12px"
            />

            <el-table v-loading="loading" :data="riderList" class="takeout-table">
               <el-table-column label="骑手姓名" prop="riderName" min-width="120" />
               <el-table-column label="电话" prop="riderPhone" align="center" min-width="130" />
               <el-table-column label="绑定会员ID" prop="memberId" align="center" width="120" />
               <el-table-column label="接单状态" align="center" width="140">
                  <template #default="scope">
                     <el-switch
                        v-model="scope.row.accepting"
                        :active-value="1"
                        :inactive-value="0"
                        :disabled="!checkPermi(['merchant:rider:edit'])"
                        @change="handleToggle(scope.row)"
                     />
                     <span style="margin-left: 8px; font-size: 12px; color: #909399">{{ scope.row.accepting === 1 ? '接单中' : '已暂停' }}</span>
                  </template>
               </el-table-column>
               <el-table-column label="绑定时间" prop="createTime" align="center" width="160" />
               <el-table-column label="操作" align="center" width="150" class-name="small-padding fixed-width">
                  <template #default="scope">
                     <el-button link type="primary" icon="Edit" @click="openEdit(scope.row)" v-hasPermi="['merchant:rider:edit']">编辑</el-button>
                     <el-button link type="danger" icon="Delete" @click="handleDelete(scope.row)" v-hasPermi="['merchant:rider:remove']">删除</el-button>
                  </template>
               </el-table-column>
            </el-table>

            <pagination v-show="total > 0" v-model:page="pageNum" v-model:limit="pageSize" :total="total" @pagination="getList" />
         </el-tab-pane>

         <!-- ===================== 申请审核 ===================== -->
         <el-tab-pane name="applies">
            <template #label>
               <el-badge :value="pendingNum" :hidden="pendingNum === 0" class="tab-badge">申请审核</el-badge>
            </template>

            <el-row :gutter="10" class="takeout-toolbar">
               <el-col :span="1.5">
                  <el-button type="info" plain icon="Refresh" @click="getApplyList">刷新</el-button>
               </el-col>
               <el-col :span="3">
                  <el-select v-model="applyStatus" placeholder="全部状态" clearable style="width: 130px" @change="handleApplyQuery">
                     <el-option label="待审核" :value="0" />
                     <el-option label="已通过" :value="1" />
                     <el-option label="已拒绝" :value="2" />
                  </el-select>
               </el-col>
               <el-col :span="6" :offset="9">
                  <el-input v-model="applyKeyword" placeholder="申请人姓名 / 电话 / 会员ID" clearable @keyup.enter="handleApplyQuery" @clear="handleApplyQuery">
                     <template #append>
                        <el-button icon="Search" @click="handleApplyQuery" />
                     </template>
                  </el-input>
               </el-col>
               <right-toolbar :showSearch="false" @queryTable="getApplyList"></right-toolbar>
            </el-row>

            <el-alert
               title="小程序会员提交的「申请成为骑手」。通过后将自动为其创建骑手档案并生效；拒绝可填写原因，会员可在小程序看到结果并重新申请。"
               type="info"
               :closable="false"
               style="margin-bottom: 12px"
            />

            <el-table v-loading="applyLoading" :data="applyList" class="takeout-table">
               <el-table-column label="申请人" prop="realName" min-width="110" />
               <el-table-column label="电话" prop="phone" align="center" min-width="130" />
               <el-table-column label="会员ID" prop="memberId" align="center" width="100" />
               <el-table-column label="审核状态" align="center" width="105">
                  <template #default="scope">
                     <el-tag :type="statusTagType(scope.row.status)">{{ statusText(scope.row.status) }}</el-tag>
                  </template>
               </el-table-column>
               <el-table-column label="审核备注" prop="auditRemark" min-width="140" :show-overflow-tooltip="true">
                  <template #default="scope">{{ scope.row.auditRemark || '-' }}</template>
               </el-table-column>
               <el-table-column label="提交时间" prop="createTime" align="center" min-width="165" />
               <el-table-column label="操作" align="center" width="170" class-name="small-padding fixed-width">
                  <template #default="scope">
                     <template v-if="scope.row.status === 0">
                        <el-button link type="primary" icon="CircleCheck" @click="handleApproveApply(scope.row)" v-hasPermi="['merchant:rider:add']">通过</el-button>
                        <el-button link type="danger" icon="CircleClose" @click="openRejectApply(scope.row)" v-hasPermi="['merchant:rider:edit']">拒绝</el-button>
                     </template>
                     <span v-else style="color: #909399">已处理</span>
                  </template>
               </el-table-column>
            </el-table>

            <pagination v-show="applyTotal > 0" v-model:page="applyPageNum" v-model:limit="applyPageSize" :total="applyTotal" @pagination="getApplyList" />
         </el-tab-pane>
      </el-tabs>

      <!-- 新增/编辑骑手弹层 -->
      <el-dialog :title="form.id ? '编辑骑手' : '新增绑定骑手'" v-model="showForm" width="460px" append-to-body>
         <el-form ref="formRef" :model="form" :rules="rules" label-width="96px">
            <el-form-item v-if="!form.id" label="会员ID" prop="memberId">
               <el-input v-model.number="form.memberId" placeholder="小程序登录会员的会员ID" maxlength="10" />
            </el-form-item>
            <el-form-item v-else label="会员ID">
               <span>{{ form.memberId }}</span>
            </el-form-item>
            <el-form-item label="骑手姓名" prop="riderName">
               <el-input v-model="form.riderName" placeholder="派单展示用姓名" maxlength="32" />
            </el-form-item>
            <el-form-item label="骑手电话" prop="riderPhone">
               <el-input v-model="form.riderPhone" placeholder="选填" maxlength="20" />
            </el-form-item>
            <el-form-item v-if="form.id" label="接单开关">
               <el-switch v-model="form.accepting" :active-value="1" :inactive-value="0" />
            </el-form-item>
         </el-form>
         <template #footer>
            <el-button type="primary" @click="submitForm">确 定</el-button>
            <el-button @click="showForm = false">取 消</el-button>
         </template>
      </el-dialog>

      <!-- 拒绝申请弹层 -->
      <el-dialog title="拒绝骑手申请" v-model="rejectOpen" width="480px" append-to-body>
         <el-form ref="rejectRef" :model="rejectForm" label-width="90px">
            <el-form-item label="申请人">
               <span>{{ rejectForm.realName }}</span>
            </el-form-item>
            <el-form-item label="拒绝原因">
               <el-input v-model="rejectForm.remark" type="textarea" :rows="3" placeholder="填写拒绝原因（会员可见，选填）" maxlength="200" show-word-limit />
            </el-form-item>
         </el-form>
         <template #footer>
            <el-button type="danger" @click="submitRejectApply">确认拒绝</el-button>
            <el-button @click="rejectOpen = false">取 消</el-button>
         </template>
      </el-dialog>
   </div>
</template>

<script setup lang="ts" name="Rider">
import { listRider, addRider, updateRider, delRider, listRiderApply, approveRiderApply, rejectRiderApply } from '@/api/merchant/rider'
import type { RiderRow, RiderApplyRow } from '@/api/merchant/rider'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()

/* ============ 骑手列表 ============ */
const loading = ref<boolean>(true)
const riderList = ref<RiderRow[]>([])
const total = ref<number>(0)
const keyword = ref<string>('')
const pageNum = ref<number>(1)
const pageSize = ref<number>(10)
const showForm = ref<boolean>(false)
const formRef = ref()

const form = ref<{ id?: number; memberId?: number; riderName: string; riderPhone: string; accepting: number }>({
   riderName: '',
   riderPhone: '',
   accepting: 1
})

const rules = {
   memberId: [{ required: true, message: '请填写会员ID', trigger: 'blur' }],
   riderName: [{ required: true, message: '请填写骑手姓名', trigger: 'blur' }]
}

/* ============ 申请审核 ============ */
const activeTab = ref<string>('riders')
const applyLoading = ref<boolean>(false)
const applyList = ref<RiderApplyRow[]>([])
const applyTotal = ref<number>(0)
const applyStatus = ref<number | undefined>(undefined)
const applyKeyword = ref<string>('')
const applyPageNum = ref<number>(1)
const applyPageSize = ref<number>(10)
const pendingNum = ref<number>(0)
const rejectOpen = ref<boolean>(false)
const rejectRef = ref()
const rejectForm = ref<{ id?: number; realName?: string; remark?: string }>({})

/** 查询骑手分页列表 */
function getList() {
   loading.value = true
   listRider({ keyword: keyword.value || undefined, pageNum: pageNum.value, pageSize: pageSize.value })
      .then(response => {
         riderList.value = response.rows || []
         total.value = response.total || 0
         loading.value = false
      })
      .catch(() => {
         loading.value = false
      })
}

/** 打开新增弹层 */
function openAdd() {
   form.value = { riderName: '', riderPhone: '', accepting: 1 }
   showForm.value = true
}

/** 打开编辑弹层 */
function openEdit(row: RiderRow) {
   form.value = { id: row.id, memberId: row.memberId, riderName: row.riderName, riderPhone: row.riderPhone, accepting: row.accepting }
   showForm.value = true
}

/** 提交新增/编辑 */
function submitForm() {
   formRef.value.validate((valid: boolean) => {
      if (!valid) return
      if (form.value.id) {
         updateRider(form.value.id, {
            riderName: form.value.riderName,
            riderPhone: form.value.riderPhone,
            accepting: form.value.accepting
         }).then(() => {
            proxy.$modal.msgSuccess('修改成功')
            showForm.value = false
            getList()
         })
      } else {
         addRider({
            memberId: form.value.memberId as number,
            riderName: form.value.riderName,
            riderPhone: form.value.riderPhone
         }).then(() => {
            proxy.$modal.msgSuccess('绑定成功，骑手可登录小程序进入配送工作台')
            showForm.value = false
            getList()
         })
      }
   })
}

/** 列表页直接启停接单 */
function handleToggle(row: RiderRow) {
   updateRider(row.id, { riderName: row.riderName, riderPhone: row.riderPhone, accepting: row.accepting })
      .then(() => {
         proxy.$modal.msgSuccess(row.accepting === 1 ? '已开启接单' : '已暂停接单')
      })
      .catch(() => {
         // 失败回滚开关状态
         row.accepting = row.accepting === 1 ? 0 : 1
      })
}

/** 删除（解绑）骑手 */
function handleDelete(row: RiderRow) {
   proxy.$modal
      .confirm('确认解绑骑手「' + row.riderName + '」？解绑后其小程序账号不再是骑手，历史配送记录保留。')
      .then(() => {
         return delRider(row.id)
      })
      .then(() => {
         proxy.$modal.msgSuccess('解绑成功')
         getList()
      })
      .catch(() => {})
}

/** 申请状态文案/标签 */
function statusText(status: number): string {
   if (status === 0) return '待审核'
   if (status === 1) return '已通过'
   return '已拒绝'
}
function statusTagType(status: number): string {
   if (status === 0) return 'warning'
   if (status === 1) return 'success'
   return 'info'
}

/** 查询申请分页列表 */
function getApplyList() {
   applyLoading.value = true
   const statusParam = applyStatus.value === undefined || applyStatus.value === null || (applyStatus.value as any) === ''
      ? undefined
      : Number(applyStatus.value)
   listRiderApply({
      status: statusParam,
      keyword: applyKeyword.value || undefined,
      pageNum: applyPageNum.value,
      pageSize: applyPageSize.value
   })
      .then(response => {
         applyList.value = response.rows || []
         applyTotal.value = response.total || 0
         applyLoading.value = false
      })
      .catch(() => {
         applyLoading.value = false
      })
}

/** 待审核数量（tab 角标） */
function loadPendingCount() {
   listRiderApply({ status: 0, pageNum: 1, pageSize: 1 })
      .then(response => {
         pendingNum.value = response.total || 0
      })
      .catch(() => {})
}

/** 切换 tab：进入申请审核时拉取列表 */
function handleTabChange(name: string | number) {
   if (name === 'applies') {
      applyPageNum.value = 1
      getApplyList()
      loadPendingCount()
   }
}

/** 申请列表查询（状态/关键字变更） */
function handleApplyQuery() {
   applyPageNum.value = 1
   getApplyList()
}

/** 审核通过 */
function handleApproveApply(row: RiderApplyRow) {
   proxy.$modal
      .confirm('确认通过「' + row.realName + '」的骑手申请？通过后将自动为其创建骑手档案。')
      .then(() => approveRiderApply(row.id))
      .then(() => {
         proxy.$modal.msgSuccess('已通过，该会员已成为骑手')
         getApplyList()
         loadPendingCount()
         getList()
      })
      .catch(() => {})
}

/** 打开拒绝弹层 */
function openRejectApply(row: RiderApplyRow) {
   rejectForm.value = { id: row.id, realName: row.realName, remark: '' }
   rejectOpen.value = true
}

/** 提交拒绝 */
function submitRejectApply() {
   rejectRiderApply(rejectForm.value.id!, rejectForm.value.remark || undefined).then(() => {
      proxy.$modal.msgSuccess('已拒绝该申请')
      rejectOpen.value = false
      getApplyList()
      loadPendingCount()
   })
}

getList()
loadPendingCount()
</script>

<style scoped>
.tab-badge {
   margin-right: 8px;
}
</style>
