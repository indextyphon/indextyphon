import request from '@/utils/request'

// 分析：返回每台设备每个货道的定价建议（只读）
export function scanPrice(data) {
  return request({
    url: '/manage/price/scan',
    method: 'post',
    data
  })
}

// 采纳单条
export function applyPrice(data) {
  return request({
    url: '/manage/price/apply',
    method: 'post',
    data
  })
}

// 批量采纳
export function applyPriceBatch(data) {
  return request({
    url: '/manage/price/applyBatch',
    method: 'post',
    data
  })
}

// 把策略模板重新下发到价签（策略页改完折扣后必须点一次）
export function applyPolicy(data) {
  return request({
    url: '/manage/price/applyPolicy',
    method: 'post',
    data
  })
}
