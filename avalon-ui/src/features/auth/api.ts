/** 登录创建浏览器会话，注销后清理页面状态。 */
import {api} from '@/shared/http'
import {acceptSession, clearSession, notifySessionChange} from './session'

export async function signIn(username: string, password: string, register: boolean) {
    if (register) await api('/api/auth/register', 'POST', {username, password}, false)
    await api('/api/auth/login', 'POST', new URLSearchParams({username, password, device: 'Web 浏览器'}), false)
    acceptSession()
    notifySessionChange()
}

export async function signOut() {
    await api('/api/auth/logout', 'POST')
    clearSession()
    notifySessionChange()
}
