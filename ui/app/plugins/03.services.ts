import { createApiWrapper } from '~/utils/api-wrapper'
import { ProspectService } from '~/services/prospect-service'
import { RunService } from '~/services/run-service'
import { UploadService } from '~/services/upload-service'
import { PrepService } from '~/services/prep-service'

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
      },
    }
  },
})
