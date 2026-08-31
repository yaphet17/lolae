import { createApiWrapper } from '~/utils/api-wrapper'
import { ProspectService } from '~/services/prospect-service'
import { RunService } from '~/services/run-service'
import { UploadService } from '~/services/upload-service'
import { PrepService } from '~/services/prep-service'
import { MappingService } from '~/services/mapping-service'
import { MeetService } from '~/services/meet-service'
import { JiraService } from '~/services/jira-service'
import { SlackService } from '~/services/slack-service'
import { HubspotService } from '~/services/hubspot-service'
import { CrmService } from '~/services/crm-service'

// Wires the API services onto the shared Axios instance and provides them as $...Service helpers.
// Components consume these rather than calling Axios directly.
export default defineNuxtPlugin({
  name: 'services',
  dependsOn: ['axios'],
  setup() {
    const { $axios } = useNuxtApp()
    const api = createApiWrapper($axios)

    return {
      provide: {
        prospectService: new ProspectService(api),
        runService: new RunService(api),
        uploadService: new UploadService(api),
        prepService: new PrepService(api),
        mappingService: new MappingService(api),
        meetService: new MeetService(api),
        jiraService: new JiraService(api),
        slackService: new SlackService(api),
        hubspotService: new HubspotService(api),
        crmService: new CrmService(api),
      },
    }
  },
})
