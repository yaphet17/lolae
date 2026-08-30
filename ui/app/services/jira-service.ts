import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { JiraConnectionRequest, JiraStatus } from '~/type/lolae'

export class JiraService {
  constructor(private readonly api: ApiWrapper) {}

  status(): Promise<ApiResponse<JiraStatus>> {
    return this.api.get('/v1/integrations/jira/status')
  }

  connect(request: JiraConnectionRequest): Promise<ApiResponse<JiraStatus>> {
    return this.api.put('/v1/integrations/jira/connection', request)
  }

  disconnect(): Promise<ApiResponse<void>> {
    return this.api.post('/v1/integrations/jira/disconnect')
  }
}
