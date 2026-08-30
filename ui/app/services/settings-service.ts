import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { IntegrationStatus } from '~/type/lolae'

export class SettingsService {
  constructor(private readonly api: ApiWrapper) {}

  integrations(): Promise<ApiResponse<IntegrationStatus>> {
    return this.api.get('/v1/integrations/status')
  }
}
