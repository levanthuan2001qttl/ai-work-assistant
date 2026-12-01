import { describe, it, expect, vi, beforeEach, type Mock } from 'vitest'
import axios, {
  AxiosError,
  type AxiosAdapter,
  type AxiosResponse,
  type InternalAxiosRequestConfig,
} from 'axios'
import { createHttpClient, type TokenResponse } from '../http'
import { isProblemDetail, toProblem } from '../problem'

type Reply = { status: number; data?: unknown }

/** Adapter giả: trả response hoặc ném AxiosError giống như axios thật khi status >= 400. */
function fakeAdapter(handler: (config: InternalAxiosRequestConfig) => Reply): AxiosAdapter {
  return async (config) => {
    const { status, data } = handler(config)
    const response = { status, data, statusText: '', headers: {}, config } as AxiosResponse
    if (status >= 400) {
      throw new AxiosError('Request failed', 'ERR_BAD_RESPONSE', config, null, response)
    }
    return response
  }
}

const tokens: TokenResponse = {
  accessToken: 'new-token',
  tokenType: 'Bearer',
  expiresIn: 900,
  user: { id: 'u1', email: 'a@b.c', fullName: 'A', timezone: 'Asia/Ho_Chi_Minh', locale: 'vi' },
}

const expiredProblem = { status: 401, code: 'TOKEN_EXPIRED', title: 'expired' }

describe('createHttpClient', () => {
  let accessToken: string | null
  let onRefreshed: Mock<(t: TokenResponse) => void>
  let onSessionExpired: Mock<() => void>

  beforeEach(() => {
    accessToken = 'old-token'
    onRefreshed = vi.fn<(t: TokenResponse) => void>((t) => {
      accessToken = t.accessToken
    })
    onSessionExpired = vi.fn<() => void>()
  })

  function setup(apiHandler: (c: InternalAxiosRequestConfig) => Reply, refreshReply: Reply) {
    const refreshHandler = vi.fn<() => Reply>(() => refreshReply)
    const refreshClient = axios.create({ adapter: fakeAdapter(refreshHandler) })
    const client = createHttpClient({
      getAccessToken: () => accessToken,
      getLocale: () => 'en',
      onRefreshed,
      onSessionExpired,
      refreshClient,
    })
    client.defaults.adapter = fakeAdapter(apiHandler)
    return { client, refreshHandler }
  }

  it('gắn Authorization và Accept-Language vào request', async () => {
    let seen: InternalAxiosRequestConfig | undefined
    const { client } = setup(
      (config) => {
        seen = config
        return { status: 200, data: 'ok' }
      },
      { status: 200, data: tokens },
    )

    await client.get('/tasks')

    expect(seen?.headers.get('Authorization')).toBe('Bearer old-token')
    expect(seen?.headers.get('Accept-Language')).toBe('en')
  })

  it('không gắn Authorization khi chưa đăng nhập', async () => {
    accessToken = null
    let seen: InternalAxiosRequestConfig | undefined
    const { client } = setup(
      (config) => {
        seen = config
        return { status: 200 }
      },
      { status: 200, data: tokens },
    )

    await client.get('/tasks')

    expect(seen?.headers.has('Authorization')).toBe(false)
  })

  it('refresh token khi gặp TOKEN_EXPIRED rồi gửi lại request', async () => {
    const { client, refreshHandler } = setup(
      (config) =>
        config.headers.get('Authorization') === 'Bearer new-token'
          ? { status: 200, data: 'retried' }
          : { status: 401, data: expiredProblem },
      { status: 200, data: tokens },
    )

    const response = await client.get('/tasks')

    expect(response.data).toBe('retried')
    expect(refreshHandler).toHaveBeenCalledTimes(1)
    expect(onRefreshed).toHaveBeenCalledWith(tokens)
    expect(onSessionExpired).not.toHaveBeenCalled()
  })

  it('các request đồng thời chỉ refresh một lần', async () => {
    const { client, refreshHandler } = setup(
      (config) =>
        config.headers.get('Authorization') === 'Bearer new-token'
          ? { status: 200 }
          : { status: 401, data: expiredProblem },
      { status: 200, data: tokens },
    )

    await Promise.all([client.get('/a'), client.get('/b'), client.get('/c')])

    expect(refreshHandler).toHaveBeenCalledTimes(1)
  })

  it('refresh thất bại thì báo hết phiên và trả lỗi gốc', async () => {
    const { client } = setup(() => ({ status: 401, data: expiredProblem }), {
      status: 401,
      data: { status: 401, code: 'UNAUTHORIZED' },
    })

    await expect(client.get('/tasks')).rejects.toBeInstanceOf(AxiosError)
    expect(onSessionExpired).toHaveBeenCalledTimes(1)
  })

  it('không refresh với lỗi 401 khác TOKEN_EXPIRED', async () => {
    const { client, refreshHandler } = setup(
      () => ({ status: 401, data: { status: 401, code: 'UNAUTHORIZED' } }),
      { status: 200, data: tokens },
    )

    await expect(client.get('/tasks')).rejects.toBeInstanceOf(AxiosError)
    expect(refreshHandler).not.toHaveBeenCalled()
  })

  it('không lặp vô hạn nếu request gửi lại vẫn bị TOKEN_EXPIRED', async () => {
    const { client, refreshHandler } = setup(() => ({ status: 401, data: expiredProblem }), {
      status: 200,
      data: tokens,
    })

    await expect(client.get('/tasks')).rejects.toBeInstanceOf(AxiosError)
    expect(refreshHandler).toHaveBeenCalledTimes(1)
  })

  it('ném lại lỗi không phải lỗi HTTP', async () => {
    const { client } = setup(
      () => {
        throw new Error('network down')
      },
      { status: 200, data: tokens },
    )

    await expect(client.get('/tasks')).rejects.toThrow('network down')
  })
})

describe('problem helpers', () => {
  it('nhận diện ProblemDetail', () => {
    expect(isProblemDetail({ status: 400, code: 'VALIDATION_ERROR' })).toBe(true)
    expect(isProblemDetail({ status: 400 })).toBe(false)
    expect(isProblemDetail(null)).toBe(false)
    expect(isProblemDetail('error')).toBe(false)
  })

  it('lấy ProblemDetail từ lỗi axios', () => {
    const problem = { status: 404, code: 'NOT_FOUND' }
    const error = new AxiosError('x', 'ERR', undefined, null, {
      status: 404,
      data: problem,
    } as AxiosResponse)

    expect(toProblem(error)).toEqual(problem)
    expect(toProblem(new Error('x'))).toBeNull()
  })
})
