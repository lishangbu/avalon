interface Authentication {
    clear(): void
    generation(): number
}

let authentication: Authentication

export class HttpError extends Error {
    constructor(
        public readonly status: number,
        message: string,
    ) {
        super(message)
    }
}

export function configureAuthentication(value: Authentication) {
    authentication = value
}

function csrfCookie() {
    const cookie = document.cookie.split('; ').find((entry) => entry.startsWith('XSRF-TOKEN='))
    return cookie ? decodeURIComponent(cookie.slice('XSRF-TOKEN='.length)) : undefined
}

async function csrfHeader(): Promise<Record<string, string>> {
    if (!csrfCookie()) {
        const response = await fetch('/api/auth/csrf')
        if (!response.ok) throw new HttpError(response.status, '无法验证请求，请重试')
    }
    const token = csrfCookie()
    if (!token) throw new Error('无法读取请求验证 Cookie')
    return {'X-XSRF-TOKEN': token}
}

export async function api<T>(path: string, method = 'GET', body?: unknown, protectedRequest = true): Promise<T> {
    const generation = authentication.generation()
    const assertSession = () => {
        if (protectedRequest && generation !== authentication.generation()) throw new Error('会话已改变，请重新操作')
    }
    const csrf = ['GET', 'HEAD', 'OPTIONS'].includes(method) ? {} : await csrfHeader()
    assertSession()
    const form = body instanceof URLSearchParams
    const response = await fetch(path, {
        method,
        headers: {...csrf, ...(!form && body !== undefined ? {'Content-Type': 'application/json'} : {})},
        body: form ? body : body === undefined ? undefined : JSON.stringify(body),
    })
    assertSession()
    if (!response.ok) {
        if (response.status === 401 && protectedRequest) authentication.clear()
        const error = (await response.json().catch(() => ({}))) as {message?: string}
        throw new HttpError(
            response.status,
            error.message ?? (response.status === 401 ? '请重新登录' : '操作未完成，请重试'),
        )
    }
    if (response.status === 204) return undefined as T
    const result = (await response.json()) as T
    assertSession()
    return result
}

export async function authenticatedStream(path: string, signal: AbortSignal): Promise<Response> {
    const generation = authentication.generation()
    const response = await fetch(path, {signal, headers: {Accept: 'text/event-stream'}})
    if (signal.aborted || generation !== authentication.generation()) throw new Error('聊天连接身份已改变')
    if (!response.ok) {
        if (response.status === 401) authentication.clear()
        throw new HttpError(response.status, '聊天连接暂时不可用')
    }
    return response
}
