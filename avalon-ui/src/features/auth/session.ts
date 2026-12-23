import {readonly, ref} from 'vue'

const signedIn = ref(false)
export const authenticated = readonly(signedIn)
let generation = 0
const sessionChanges = typeof BroadcastChannel === 'undefined' ? undefined : new BroadcastChannel('avalon.session')
sessionChanges?.addEventListener('message', clearSession)

export function sessionGeneration() {
    return generation
}

export function acceptSession() {
    generation++
    signedIn.value = true
}

export function notifySessionChange() {
    sessionChanges?.postMessage('changed')
}

export function clearSession() {
    generation++
    signedIn.value = false
}

export async function restoreSession() {
    const startedAt = generation
    const response = await fetch('/api/auth/session')
    if (startedAt !== generation) return false
    if (response.status === 401) {
        clearSession()
        return false
    }
    if (!response.ok) throw new Error('暂时无法恢复会话，请稍后重试')
    acceptSession()
    return true
}
