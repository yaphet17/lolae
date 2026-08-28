import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { AcceptedResponse, UploadRequest } from '~/type/lolae'

export class UploadService {
  constructor(private readonly api: ApiWrapper) {}

  upload(request: UploadRequest): Promise<ApiResponse<AcceptedResponse>> {
    return this.api.post('/v1/uploads', request)
  }
}
