import type { AxiosInstance, AxiosError } from 'axios'
import { ApiResponse, type ParsedApiError } from '~/type/api-response'

interface HttpClient {
  get<T>(url: string): Promise<{ data: T, status: number }>
  post<T>(url: string, data?: unknown): Promise<{ data: T, status: number }>
  put<T>(url: string, data?: unknown): Promise<{ data: T, status: number }>
  patch<T>(url: string, data?: unknown): Promise<{ data: T, status: number }>
  delete<T>(url: string): Promise<{ data: T, status: number }>
}

function parseApiError(error: AxiosError): ParsedApiError {
  const response = error.response
  if (!response) {
    return { message: 'Network error. Please check your connection.', status: 0 }
  }
  // The API reports failures as RFC 7807 problem details, which carry the explanation in `detail`.
  const data = response.data as Record<string, unknown> | undefined
  return {
    message: (data?.detail as string) ?? (data?.message as string) ?? error.message
      ?? 'An unexpected error occurred.',
    status: response.status,
    errors: data?.errors as Record<string, string[]> | undefined,
  }
}

const MAX_RETRIES = 3
const BASE_DELAY_MS = 500

export class ApiWrapper {
  constructor(private readonly client: HttpClient) {}

  get<T>(url: string): Promise<ApiResponse<T>> {
    return this.execute(() => this.client.get<T>(url))
  }

  post<T>(url: string, data?: unknown): Promise<ApiResponse<T>> {
    return this.execute(() => this.client.post<T>(url, data))
  }

  put<T>(url: string, data?: unknown): Promise<ApiResponse<T>> {
    return this.execute(() => this.client.put<T>(url, data))
  }

  patch<T>(url: string, data?: unknown): Promise<ApiResponse<T>> {
    return this.execute(() => this.client.patch<T>(url, data))
  }

  delete<T>(url: string): Promise<ApiResponse<T>> {
    return this.execute(() => this.client.delete<T>(url))
  }

  private async execute<T>(
    fn: () => Promise<{ data: T, status: number }>,
    attempt = 0,
  ): Promise<ApiResponse<T>> {
    try {
      const response = await fn()
      return ApiResponse.success(response.data, response.status)
    } catch (err) {
      const axiosError = err as AxiosError
      const status = axiosError.response?.status ?? 0
      if ((status === 429 || status === 503) && attempt < MAX_RETRIES) {
        const delay = BASE_DELAY_MS * 2 ** attempt
        await new Promise(resolve => setTimeout(resolve, delay))
        return this.execute(fn, attempt + 1)
      }
      return ApiResponse.error(parseApiError(axiosError))
    }
  }
}

export function createApiWrapper(axios: AxiosInstance): ApiWrapper {
  return new ApiWrapper(axios)
}
