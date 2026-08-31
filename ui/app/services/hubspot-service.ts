import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { HubSpotConnectionRequest, HubSpotStatus } from '~/type/lolae'

export class HubspotService {
  constructor(private readonly api: ApiWrapper) {}

  status(): Promise<ApiResponse<HubSpotStatus>> {
    return this.api.get('/v1/integrations/hubspot/status')
  }

  connect(request: HubSpotConnectionRequest): Promise<ApiResponse<HubSpotStatus>> {
    return this.api.put('/v1/integrations/hubspot/connection', request)
  }

  disconnect(): Promise<ApiResponse<void>> {
    return this.api.post('/v1/integrations/hubspot/disconnect')
  }
}
