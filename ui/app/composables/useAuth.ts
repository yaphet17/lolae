import { signInWithEmailAndPassword, signOut, type Auth, type UserCredential } from 'firebase/auth'

/** Thin wrapper over the Firebase Auth instance provided by the client plugin. */
export function useAuth() {
  const auth = () => useNuxtApp().$firebaseAuth as Auth

  function login(email: string, password: string): Promise<UserCredential> {
    return signInWithEmailAndPassword(auth(), email, password)
  }

  function logout(): Promise<void> {
    return signOut(auth())
  }

  function getIdToken(forceRefresh = false): Promise<string | null> {
    const user = auth().currentUser
    return user ? user.getIdToken(forceRefresh) : Promise.resolve(null)
  }

  return { login, logout, getIdToken }
}
