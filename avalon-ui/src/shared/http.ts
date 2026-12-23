interface Authentication {
    clear(message?: string): void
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

function defaultErrorMessage(status: number) {
    return (
        {
            400: '请求内容有误，请检查后重试',
            403: '当前操作没有权限',
            404: '请求的内容已不存在或已变化',
            409: '操作与当前状态冲突，请刷新后重试',
            429: '操作太频繁，请稍后再试',
            500: '服务器暂时不可用，请稍后再试',
        }[status] ?? (status >= 500 ? '服务器暂时不可用，请稍后再试' : '操作未完成，请重试')
    )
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
        if (response.status === 401 && protectedRequest)
            authentication.clear('登录已失效，可能是账号在其他位置重新登录。')
        const error = (await response.json().catch(() => ({}))) as {message?: string}
        throw new HttpError(
            response.status,
            error.message ??
                (response.status === 401 ? '登录已失效，请重新登录' : defaultErrorMessage(response.status)),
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
        if (response.status === 401) authentication.clear('登录已失效，可能是账号在其他位置重新登录。')
        throw new HttpError(response.status, '聊天连接暂时不可用')
    }
    return response
}
