import {readonly, ref} from 'vue'

const signedIn = ref(false)
export const authenticated = readonly(signedIn)
const sessionMessage = ref('')
export const authenticationMessage = readonly(sessionMessage)
let generation = 0
const sessionChanges = typeof BroadcastChannel === 'undefined' ? undefined : new BroadcastChannel('avalon.session')
sessionChanges?.addEventListener('message', () => clearSession('账号已在其他位置登录，当前会话已退出。'))

export function sessionGeneration() {
    return generation
}

export function acceptSession() {
    generation++
    sessionMessage.value = ''
    signedIn.value = true
}

export function notifySessionChange() {
    sessionChanges?.postMessage('changed')
}

export function clearSession(message = '') {
    generation++
    signedIn.value = false
    if (message) sessionMessage.value = message
}

export async function restoreSession() {
    const startedAt = generation
    const response = await fetch('/api/auth/session')
    if (startedAt !== generation) return false
    if (response.status === 401) {
        clearSession('登录已失效，可能是账号在其他位置重新登录。')
        return false
    }
    if (!response.ok) throw new Error('暂时无法恢复会话，请稍后重试')
    acceptSession()
    return true
}
