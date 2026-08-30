import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { MeetConnectResponse, MeetConnectionStatus } from '~/type/lolae'

export class MeetService {
  constructor(private readonly api: ApiWrapper) {}

  status(): Promise<ApiResponse<MeetConnectionStatus>> {
    return this.api.get('/v1/integrations/meet/status')
  }

  connectUrl(): Promise<ApiResponse<MeetConnectResponse>> {
    return this.api.get('/v1/integrations/meet/connect')
  }

  disconnect(): Promise<ApiResponse<void>> {
    return this.api.post('/v1/integrations/meet/disconnect')
  }
}
