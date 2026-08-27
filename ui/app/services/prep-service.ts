import type { ApiWrapper } from '~/utils/api-wrapper'
import type { ApiResponse } from '~/type/api-response'
import type { PrepSummary } from '~/type/lolae'

export class PrepService {
  constructor(private readonly api: ApiWrapper) {}

  /** Runs a full prep tick now: prep briefs for eligible prospects + any new cross-prospect signals. */
  runNow(): Promise<ApiResponse<PrepSummary>> {
    return this.api.post('/v1/prep')
  }

  /** Posts a prep brief for a single prospect now. */
  runForProspect(prospectId: string): Promise<ApiResponse<{ channel: string, ref: string, url: string }>> {
    return this.api.post(`/v1/prep/prospects/${prospectId}`)
  }
}
