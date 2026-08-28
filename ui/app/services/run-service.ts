import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { RunDetail, RunSummary } from '~/type/lolae'

export class RunService {
  constructor(private readonly api: ApiWrapper) {}

  list(prospectId?: string, limit = 50): Promise<ApiResponse<RunSummary[]>> {
    const params = new URLSearchParams()
    if (prospectId) params.set('prospectId', prospectId)
    params.set('limit', String(limit))
    return this.api.get(`/v1/runs?${params.toString()}`)
  }

  get(id: string): Promise<ApiResponse<RunDetail>> {
    return this.api.get(`/v1/runs/${id}`)
  }
}
