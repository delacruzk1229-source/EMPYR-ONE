import React, { useEffect, useMemo, useState } from "react";
import { createRoot } from "react-dom/client";
import {
  initializeApp, getApps
} from "firebase/app";
import {
  getAuth, GoogleAuthProvider, onAuthStateChanged, signInWithPopup, signOut
} from "firebase/auth";
import { getFirestore } from "firebase/firestore";
import {
  Activity, Bell, CalendarDays, ChevronRight, CircleUserRound, Command,
  Download, Home, LogOut, Menu, MessageCircle, Newspaper, ShieldCheck,
  Users, X
} from "lucide-react";
import "./style.css";

// Firebase Web App config supplied for the existing EMPYR project.
// These client config values are public by design; access is protected by Firebase Auth and Firestore rules.
const config = {
  apiKey: "AIzaSyBt0c7lF0WQr3HyWOeWxqW7-1Uw8u-Jag4",
  authDomain: "gen-lang-client-0921431379.firebaseapp.com",
  projectId: "gen-lang-client-0921431379",
  storageBucket: "gen-lang-client-0921431379.firebasestorage.app",
  messagingSenderId: "317065482311",
  appId: "1:317065482311:web:9b7438fe5ed5eedf8f2162"
};
const databaseId = import.meta.env.VITE_FIRESTORE_DATABASE_ID || "ai-studio-android-empyrone-08c01561-9dae-4159-aa14-039c64ac41da";
const configured = Boolean(config.apiKey && config.authDomain && config.projectId && config.appId);
const app = configured ? (getApps()[0] || initializeApp(config)) : null;
const auth = app ? getAuth(app) : null;
// This is the existing named Firestore database used by the Android client.
export const db = app ? getFirestore(app, databaseId) : null;

const nav = [
  { label: "Overview", icon: Home, group: "WORKSPACE" },
  { label: "Members", icon: Users, group: "WORKSPACE" },
  { label: "Messages", icon: MessageCircle, group: "WORKSPACE" },
  { label: "Community", icon: Activity, group: "WORKSPACE" },
  { label: "Announcements", icon: Newspaper, group: "ORGANIZATION" },
  { label: "Events", icon: CalendarDays, group: "ORGANIZATION" },
  { label: "Notifications", icon: Bell, group: "ORGANIZATION" },
  { label: "Admin Console", icon: ShieldCheck, group: "MANAGEMENT" }
];

function App() {
  const [user, setUser] = useState(null);
  const [authReady, setAuthReady] = useState(!configured);
  const [active, setActive] = useState("Overview");
  const [menuOpen, setMenuOpen] = useState(false);
  const [installPrompt, setInstallPrompt] = useState(null);
  const [busy, setBusy] = useState(false);
  const [error, setError] = useState("");

  useEffect(() => {
    if (!auth) return;
    return onAuthStateChanged(auth, (next) => { setUser(next); setAuthReady(true); });
  }, []);

  useEffect(() => {
    const handler = (event) => { event.preventDefault(); setInstallPrompt(event); };
    window.addEventListener("beforeinstallprompt", handler);
    return () => window.removeEventListener("beforeinstallprompt", handler);
  }, []);

  useEffect(() => {
    if ("serviceWorker" in navigator && import.meta.env.PROD) {
      navigator.serviceWorker.register("/sw.js").catch((err) => console.warn("PWA service worker:", err));
    }
  }, []);

  const initials = useMemo(() => {
    const label = user?.displayName || user?.email || "EMPYR";
    return label.split(/[ @._-]+/).filter(Boolean).slice(0, 2).map((s) => s[0].toUpperCase()).join("");
  }, [user]);

  async function handleGoogleSignIn() {
    if (!auth) return;
    setBusy(true); setError("");
    try {
      const provider = new GoogleAuthProvider();
      provider.setCustomParameters({ prompt: "select_account" });
      await signInWithPopup(auth, provider);
    } catch (err) {
      setError(err?.code === "auth/unauthorized-domain"
        ? "This website domain must be added to Firebase Authentication → Settings → Authorized domains."
        : (err?.message || "Google sign-in could not be completed."));
    } finally { setBusy(false); }
  }

  async function handleSignOut() {
    if (!auth) return;
    setBusy(true);
    try { await signOut(auth); setActive("Overview"); }
    catch (err) { setError(err?.message || "Unable to sign out."); }
    finally { setBusy(false); }
  }

  async function installApp() {
    if (!installPrompt) return;
    await installPrompt.prompt();
    setInstallPrompt(null);
  }

  if (!authReady) return <div className="boot"><div className="brand-mark">E</div><span>CONNECTING TO EMPYR</span><div className="loader" /></div>;

  if (!user) return <main className="auth-page">
    <div className="auth-glow" />
    <section className="auth-card">
      <div className="brand-lockup"><div className="brand-mark">E</div><div><b>EMPYR</b><span>CONNECT</span></div></div>
      <div className="eyebrow">ONE COMMUNITY. CONNECTED EVERYWHERE.</div>
      <h1>Your people.<br/><em>Your place.</em></h1>
      <p className="muted">A shared space for the EMPYR International community — on your phone, tablet, and desktop.</p>
      {!configured ? <div className="setup-notice"><b>Web connection setup required</b><p>Add the Firebase Web App configuration to the deployment environment. The existing Android app and its sign-in are not affected.</p></div> :
        <button className="google-button" onClick={handleGoogleSignIn} disabled={busy}><GoogleGlyph/>{busy ? "Connecting…" : "Continue with Google"}</button>}
      {error && <p className="error-text">{error}</p>}
      <div className="auth-foot"><ShieldCheck size={15}/> Secure sign-in through EMPYR Firebase</div>
    </section>
  </main>;

  return <div className="app-frame">
    <aside className={`sidebar ${menuOpen ? "open" : ""}`}>
      <div className="side-brand"><div className="brand-mark small">E</div><div><b>EMPYR</b><span>CONNECT</span></div><button className="icon-button close-menu" onClick={() => setMenuOpen(false)} aria-label="Close menu"><X size={18}/></button></div>
      <div className="workspace-label">INTERNATIONAL</div>
      {["WORKSPACE", "ORGANIZATION", "MANAGEMENT"].map((group) => <div className="nav-group" key={group}>
        <div className="nav-heading">{group}</div>
        {nav.filter((item) => item.group === group).map(({label, icon: Icon}) => <button key={label} className={`nav-link ${active === label ? "selected" : ""}`} onClick={() => {setActive(label); setMenuOpen(false);}}>
          <Icon size={18}/><span>{label}</span>{active === label && <ChevronRight size={15} className="nav-chevron"/>}
        </button>)}
      </div>)}
      <div className="sidebar-bottom">
        {installPrompt && <button className="install-link" onClick={installApp}><Download size={16}/> Install EMPYR CONNECT</button>}
        <div className="profile-mini"><div className="avatar">{user.photoURL ? <img src={user.photoURL} alt=""/> : initials}</div><div className="profile-copy"><b>{user.displayName || "EMPYR Member"}</b><span>{user.email}</span></div><button className="icon-button" onClick={handleSignOut} disabled={busy} title="Sign out"><LogOut size={17}/></button></div>
      </div>
    </aside>
    {menuOpen && <button className="scrim" aria-label="Close navigation" onClick={() => setMenuOpen(false)}/>}
    <main className="main-area">
      <header className="topbar"><div className="topbar-left"><button className="icon-button mobile-menu" onClick={() => setMenuOpen(true)} aria-label="Open menu"><Menu size={21}/></button><span>EMPYR INTERNATIONAL</span><ChevronRight size={14}/><b>{active}</b></div><div className="topbar-right"><span className="live-dot"/> SHARED WORKSPACE <div className="avatar top-avatar">{user.photoURL ? <img src={user.photoURL} alt=""/> : initials}</div></div></header>
      <section className="content">
        <div className="welcome-row"><div><div className="eyebrow">EMPYR INTERNATIONAL / CONNECTED</div><h1>{active === "Overview" ? "Welcome back." : active}</h1><p className="muted">{active === "Overview" ? "Your community, all in one place." : `Your ${active.toLowerCase()} workspace.`}</p></div><div className="welcome-actions">{installPrompt && <button className="outline-button" onClick={installApp}><Download size={16}/> Install app</button>}<div className="secure-pill"><ShieldCheck size={15}/> Account connected</div></div></div>
        <div className="hero-panel"><div className="hero-copy"><div className="eyebrow gold">THE EMPYR NETWORK</div><h2>One community.<br/><span>Every device.</span></h2><p>Stay connected with EMPYR International wherever you are.</p><div className="hero-status"><span className="live-dot"/> Signed in as {user.email}</div></div><div className="hero-symbol"><Command size={94} strokeWidth={0.7}/><div className="orbit orbit-one"/><div className="orbit orbit-two"/></div></div>
        <div className="section-heading"><div><h2>Your workspace</h2><p className="muted">The main EMPYR CONNECT areas</p></div><span className="section-count">08 AREAS</span></div>
        <div className="module-grid">{nav.map(({label, icon: Icon}, index) => <button className="module-card" key={label} onClick={() => setActive(label)}><div className="module-icon"><Icon size={20}/></div><div><b>{label}</b><span>{index === 0 ? "Your EMPYR home" : "Open workspace"}</span></div><ChevronRight size={17} className="module-arrow"/></button>)}</div>
        <div className="build-note"><div className="note-icon"><Activity size={18}/></div><div><b>Cross-platform rollout in progress</b><p>This web app foundation is connected to the shared sign-in. Each workspace will be connected to its existing live data and actions as its feature port is completed. Your Android app remains separate and unchanged.</p></div></div>
        {error && <p className="error-text">{error}</p>}
        <footer>EMPYR CONNECT <span>•</span> ONE COMMUNITY, CONNECTED EVERYWHERE</footer>
      </section>
    </main>
  </div>;
}

function GoogleGlyph() {
  return <svg width="19" height="19" viewBox="0 0 48 48" aria-hidden="true"><path fill="#EA4335" d="M24 9.5c3.54 0 6.71 1.22 9.21 3.6l6.85-6.85C35.9 2.38 30.47 0 24 0 14.62 0 6.51 5.38 2.56 13.22l7.98 6.19C12.43 13.72 17.74 9.5 24 9.5Z"/><path fill="#4285F4" d="M46.98 24.55c0-1.57-.15-3.09-.38-4.55H24v9.02h12.94c-.58 2.96-2.25 5.48-4.73 7.18l7.62 5.91c4.45-4.1 7.15-10.15 7.15-17.56Z"/><path fill="#FBBC05" d="M10.53 28.59A14.4 14.4 0 0 1 9.75 24c0-1.59.27-3.13.76-4.59l-7.98-6.19A23.9 23.9 0 0 0 0 24c0 3.87.93 7.53 2.56 10.78l7.97-6.19Z"/><path fill="#34A853" d="M24 48c6.48 0 11.93-2.13 15.9-5.89l-7.62-5.91c-2.12 1.42-4.84 2.26-8.28 2.26-6.26 0-11.57-4.22-13.47-9.91l-7.98 6.19C6.51 42.62 14.62 48 24 48Z"/></svg>;
}

createRoot(document.getElementById("root")).render(<React.StrictMode><App/></React.StrictMode>);
