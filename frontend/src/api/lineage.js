import axios from 'axios'

const api = axios.create({
  baseURL: '/api/sqllineage',
  timeout: 60000
})

export function listAnalyses() {
  return api.get('/analyses')
}

export function getAnalysisDetail(id) {
  return api.get(`/analyses/${id}`)
}

export function deleteAnalysis(id) {
  return api.delete(`/analyses/${id}`)
}

export function analyzeSql(sqlText) {
  return api.post('/analyze/sql', sqlText, {
    headers: { 'Content-Type': 'text/plain' }
  })
}

export function analyzeRequest(request) {
  return api.post('/analyze', request)
}
