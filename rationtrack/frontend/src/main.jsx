import { useState } from 'react'
import { createRoot } from 'react-dom/client'
import { api } from './api'
import { Form } from './ui'
import { Cardholder, Shopkeeper, Officer } from './views'
import './style.css'

const views = { CARDHOLDER: Cardholder, SHOPKEEPER: Shopkeeper, OFFICER: Officer }

function App() {
  const [user, setUser] = useState(() => JSON.parse(sessionStorage.getItem('user') || 'null'))
  if (!user) return (
    <main className="login"><section><h1>RationTrack</h1>
      <Form submit="Log in" fields={[{ name: 'username', label: 'Username' }, { name: 'password', label: 'Password', type: 'password' }]}
        onSubmit={async v => {
          const s = await api('/login', v)
          sessionStorage.setItem('token', s.token); sessionStorage.setItem('user', JSON.stringify(s.user)); setUser(s.user)
        }} />
    </section></main>)
  const View = views[user.role]
  return (<>
    <header><strong>RationTrack</strong><span>{user.fullName}</span>
      <button onClick={() => { sessionStorage.clear(); setUser(null) }}>Log out</button></header>
    <main><View user={user} /></main>
  </>)
}

createRoot(document.getElementById('root')).render(<App />)
