import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { ProspectDetail, ProspectSummary } from '~/type/lolae'

export class ProspectService {
  constructor(private readonly api: ApiWrapper) {}

  list(q?: string): Promise<ApiResponse<ProspectSummary[]>> {
    const query = q && q.trim() ? `?q=${encodeURIComponent(q.trim())}` : ''
    return this.api.get(`/v1/prospects${query}`)
  }

  get(id: string): Promise<ApiResponse<ProspectDetail>> {
    return this.api.get(`/v1/prospects/${id}`)
  }
}
