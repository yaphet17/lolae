import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { PendingMapping, ResolveMappingRequest, ResolveMappingResponse } from '~/type/lolae'

export class MappingService {
  constructor(private readonly api: ApiWrapper) {}

  list(): Promise<ApiResponse<PendingMapping[]>> {
    return this.api.get('/v1/pending-mappings')
  }

  resolve(runId: string, request: ResolveMappingRequest): Promise<ApiResponse<ResolveMappingResponse>> {
    return this.api.post(`/v1/pending-mappings/${runId}/resolve`, request)
  }
}
