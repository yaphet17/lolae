export interface ParsedApiError {
  message: string
  status: number
  errors?: Record<string, string[]>
}

/** Uniform result wrapper for every service call (mirrors saba-ui). Check {@link isSuccessResponse}. */
export class ApiResponse<TData = unknown> {
  constructor(
    private readonly statusCode: number,
    private readonly _data: TData | null,
    private readonly _error: ParsedApiError | null,
  ) {}

  get data(): TData | null {
    return this._data
  }

  get error(): ParsedApiError | null {
    return this._error
  }

  isSuccessResponse(): boolean {
    return this.statusCode >= 200 && this.statusCode < 300
  }

  isClientErrorResponse(): boolean {
    return this.statusCode >= 400 && this.statusCode < 500
  }

  isServerErrorResponse(): boolean {
    return this.statusCode >= 500
  }

  static success<TData>(data: TData, status = 200): ApiResponse<TData> {
    return new ApiResponse(status, data, null)
  }

  static error<TData = unknown>(error: ParsedApiError): ApiResponse<TData> {
    return new ApiResponse<TData>(error.status, null, error)
  }
}
