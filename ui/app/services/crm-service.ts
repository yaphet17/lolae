import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { CrmProposal } from '~/type/lolae'

export class CrmService {
  constructor(private readonly api: ApiWrapper) {}

  proposals(): Promise<ApiResponse<CrmProposal[]>> {
    return this.api.get('/v1/crm/proposals')
  }

  apply(id: string, keys: string[]): Promise<ApiResponse<CrmProposal>> {
    return this.api.post(`/v1/crm/proposals/${id}/apply`, { keys })
  }

  reject(id: string): Promise<ApiResponse<CrmProposal>> {
    return this.api.post(`/v1/crm/proposals/${id}/reject`)
  }
}
