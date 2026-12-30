import { useCallback, useEffect, useState } from 'react'
import { api } from './api'

export function useData(path) {
  const [data, setData] = useState([])
  const [error, setError] = useState('')
  const reload = useCallback(() => {
    if (path) api(path).then(d => { setData(d); setError('') }).catch(e => setError(e.message))
    else setData([])
  }, [path])
  useEffect(reload, [reload])
  return [data, reload, error]
}

export function Form({ fields, onSubmit, submit }) {
  const [msg, setMsg] = useState({})
  async function handle(e) {
    e.preventDefault()
    const form = e.target
    try { await onSubmit(Object.fromEntries(new FormData(form))); form.reset(); setMsg({ ok: 'Saved' }) }
    catch (err) { setMsg({ error: err.message }) }
  }
  return (
    <form onSubmit={handle}>
      {fields.map(f => f.options
        ? <select key={f.name} name={f.name} required aria-label={f.label}><option value="">{f.label}</option>
            {f.options.map(([v, l]) => <option key={v} value={v}>{l}</option>)}</select>
        : <input key={f.name} name={f.name} type={f.type || 'text'} placeholder={f.label} aria-label={f.label} required step="0.01" />)}
      <button>{submit}</button>
      {msg.error && <span className="error">{msg.error}</span>}{msg.ok && <span className="ok">{msg.ok}</span>}
    </form>
  )
}

export function Table({ title, head, rows, error }) {
  return (
    <section><h2>{title}</h2>{error && <p className="error">{error}</p>}
      {rows.length === 0 ? <p>Nothing here yet.</p> : (
        <table><thead><tr>{head.map(h => <th key={h}>{h}</th>)}</tr></thead>
          <tbody>{rows.map((r, i) => <tr key={i}>{r.map((c, j) => <td key={j}>{c}</td>)}</tr>)}</tbody></table>)}
    </section>
  )
}

export const date = d => new Date(d).toLocaleString('en-IN')
