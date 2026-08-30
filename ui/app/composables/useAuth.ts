import {
  createUserWithEmailAndPassword,
  GoogleAuthProvider,
  sendEmailVerification,
  signInWithEmailAndPassword,
  signInWithPopup,
  signOut,
  type Auth,
  type UserCredential,
} from 'firebase/auth'

/** Thin wrapper over the Firebase Auth instance provided by the client plugin. */
export function useAuth() {
  const auth = () => useNuxtApp().$firebaseAuth as Auth

  function login(email: string, password: string): Promise<UserCredential> {
    return signInWithEmailAndPassword(auth(), email, password)
  }

  /** Creates a native email+password account and immediately sends the verification email. */
  async function signup(email: string, password: string): Promise<UserCredential> {
    const credential = await createUserWithEmailAndPassword(auth(), email, password)
    await sendEmailVerification(credential.user)
    return credential
  }

  /** Sign in / sign up with Google. Google accounts arrive already email-verified. */
  function loginWithGoogle(): Promise<UserCredential> {
    return signInWithPopup(auth(), new GoogleAuthProvider())
  }

  /** Re-sends the verification email to the currently signed-in user. */
  function resendVerification(): Promise<void> {
    const user = auth().currentUser
    return user ? sendEmailVerification(user) : Promise.resolve()
  }

  /**
   * Refreshes the local user record from the server so a just-completed verification is reflected, and
   * syncs the auth store — `user.reload()` does not fire `onAuthStateChanged`, so the store would
   * otherwise keep the stale unverified flag and the route guard would bounce the user.
   */
  async function reloadUser(): Promise<boolean> {
    const user = auth().currentUser
    if (!user) {
      return false
    }
    await user.reload()
    useAuthStore().setUser({
      uid: user.uid,
      email: user.email,
      emailVerified: user.emailVerified,
      providerId: user.providerData[0]?.providerId ?? null,
    })
    return user.emailVerified
  }

  function logout(): Promise<void> {
    return signOut(auth())
  }

  function getIdToken(forceRefresh = false): Promise<string | null> {
    const user = auth().currentUser
    return user ? user.getIdToken(forceRefresh) : Promise.resolve(null)
  }

  return { login, signup, loginWithGoogle, resendVerification, reloadUser, logout, getIdToken }
}
