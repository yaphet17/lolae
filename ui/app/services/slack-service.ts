import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { SlackConnectionRequest, SlackStatus } from '~/type/lolae'

export class SlackService {
  constructor(private readonly api: ApiWrapper) {}

  status(): Promise<ApiResponse<SlackStatus>> {
    return this.api.get('/v1/integrations/slack/status')
  }

  connect(request: SlackConnectionRequest): Promise<ApiResponse<SlackStatus>> {
    return this.api.put('/v1/integrations/slack/connection', request)
  }

  disconnect(): Promise<ApiResponse<void>> {
    return this.api.post('/v1/integrations/slack/disconnect')
  }
}
