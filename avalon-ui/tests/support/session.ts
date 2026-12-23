import {expect, request, type BrowserContext, type APIRequestContext} from '@playwright/test'

export type SessionCookies = Awaited<ReturnType<APIRequestContext['storageState']>>['cookies']

async function csrf(client: APIRequestContext, base: string) {
    expect((await client.get(base + '/api/auth/csrf')).status()).toBe(204)
    return (await client.storageState()).cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')!.value
}

export async function registerSession(
    base: string,
    credentials: {username: string; password: string; device?: string},
) {
    const client = await request.newContext()
    try {
        const first = await csrf(client, base)
        expect(
            (
                await client.post(base + '/api/auth/register', {
                    data: {username: credentials.username, password: credentials.password},
                    headers: {'X-XSRF-TOKEN': first},
                })
            ).status(),
        ).toBe(204)
        expect(
            (
                await client.post(base + '/api/auth/login', {
                    form: credentials,
                    headers: {'X-XSRF-TOKEN': first},
                })
            ).status(),
        ).toBe(204)
        await csrf(client, base)
        return (await client.storageState()).cookies
    } finally {
        await client.dispose()
    }
}

export function sessionHeaders(cookies: SessionCookies) {
    return {
        Cookie: cookies.map(({name, value}) => name + '=' + value).join('; '),
        'X-XSRF-TOKEN': cookies.find((cookie) => cookie.name === 'XSRF-TOKEN')!.value,
    }
}

export async function useSession(context: BrowserContext, cookies: SessionCookies) {
    await context.addCookies(cookies)
}
