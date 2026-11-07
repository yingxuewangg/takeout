<template>
   <div class="app-container takeout-page">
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
         title="骑手身份来自小程序登录会员：先用会员账号登录小程序「我的」页查看会员ID，再在此绑定。暂停接单后骑手不再进入抢单大厅，手上进行中的配送仍可完成。"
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
            <el-button @click="showForm = false">取 消</el-button>
            <el-button type="primary" @click="submitForm">确 定</el-button>
         </template>
      </el-dialog>
   </div>
</template>

<script setup lang="ts" name="Rider">
import { listRider, addRider, updateRider, delRider } from '@/api/merchant/rider'
import type { RiderRow } from '@/api/merchant/rider'
import { checkPermi } from '@/utils/permission'

const { proxy } = getCurrentInstance()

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

getList()
</script>
