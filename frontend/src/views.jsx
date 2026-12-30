import { useState } from 'react'
import { api } from './api'
import { useData, Form, Table, date } from './ui'

const quotaRows = q => q.map(x => [x.item.name, `${x.item.monthlyQuota} ${x.item.unit}`, x.used, x.remaining, x.shopStock])
const quotaHead = ['Item', 'Monthly quota', 'Used', 'Remaining', 'Shop stock']
const txnRows = t => t.map(x => [date(x.createdAt), x.cardholder.fullName, x.item.name, `${x.quantity} ${x.item.unit}`])
const txnHead = ['Date', 'Card', 'Item', 'Quantity']
const complaintHead = ['Filed', 'Shop', 'By', 'Subject', 'Details', 'Status', 'Officer note']
const complaintRow = c => [date(c.createdAt), c.shop.name, c.cardholder.fullName, c.subject, c.description,
  <span className={c.status}>{c.status}</span>, c.note]

export function Cardholder() {
  const [quota, , qe] = useData('/quota')
  const [txns, , te] = useData('/transactions')
  const [complaints, reload, ce] = useData('/complaints')
  return (<>
    <Table title="This month" head={quotaHead} rows={quotaRows(quota)} error={qe} />
    <section><h2>File a complaint</h2>
      <Form submit="Submit" fields={[{ name: 'subject', label: 'Subject' }, { name: 'description', label: 'What happened?' }]}
        onSubmit={async v => { await api('/complaints', v); reload() }} />
    </section>
    <Table title="My complaints" head={complaintHead} rows={complaints.map(complaintRow)} error={ce} />
    <Table title="My purchases" head={txnHead} rows={txnRows(txns)} error={te} />
  </>)
}

export function Shopkeeper({ user }) {
  const [cards] = useData('/cardholders')
  const [items] = useData('/items')
  const [stock, reloadStock] = useData('/stock')
  const [txns, reloadTxns] = useData('/transactions')
  const [complaints] = useData('/complaints')
  const [card, setCard] = useState('')
  const [quota, reloadQuota] = useData(card && `/quota?cardholderId=${card}`)
  const itemField = { name: 'itemId', label: 'Item', options: items.map(i => [i.id, i.name]) }
  const refresh = () => { reloadStock(); reloadTxns(); reloadQuota() }
  return (<>
    <section><h2>Issue ration</h2>
      <p><select value={card} onChange={e => setCard(e.target.value)} aria-label="Card">
        <option value="">Choose a card</option>{cards.map(c => <option key={c.id} value={c.id}>{c.username} - {c.fullName}</option>)}
      </select></p>
      {card && <Form submit="Issue" fields={[itemField, { name: 'quantity', label: 'Quantity', type: 'number' }]}
        onSubmit={async v => { await api('/issue', { ...v, cardholderId: card }); refresh() }} />}
    </section>
    {card && <Table title="Card quota" head={quotaHead} rows={quotaRows(quota)} />}
    <section><h2>Add stock</h2>
      <Form submit="Add" fields={[itemField, { name: 'quantity', label: 'Quantity received', type: 'number' }]}
        onSubmit={async v => { await api('/stock', { ...v, shopId: user.shop.id }); refresh() }} />
    </section>
    <Table title="Stock" head={['Item', 'Available']} rows={stock.map(s => [s.item.name, `${s.quantity} ${s.item.unit}`])} />
    <Table title="Recent issues" head={txnHead} rows={txnRows(txns)} />
    <Table title="Complaints about this shop" head={complaintHead} rows={complaints.map(complaintRow)} />
  </>)
}

export function Officer() {
  const [stats, reloadStats, se] = useData('/dashboard')
  const [shops, reloadShops] = useData('/shops')
  const [complaints, reload, ce] = useData('/complaints')
  const shopField = { name: 'shopId', label: 'Shop', options: shops.map(s => [s.id, `${s.code} - ${s.name}`]) }
  return (<>
    <Table title="Shops" head={['Shop', 'Area', 'Open complaints', 'Escalated', 'Low stock']} error={se}
      rows={stats.map(s => [s.shop.name, s.shop.area, s.openComplaints, s.escalated, s.lowStock.join(', ') || 'None'])} />
    <Table title="Complaints" head={[...complaintHead, 'Action']} error={ce}
      rows={complaints.map(c => [...complaintRow(c), c.status !== 'RESOLVED' &&
        <Form submit="Update" fields={[{ name: 'status', label: 'Status', options: [['IN_PROGRESS', 'In progress'], ['RESOLVED', 'Resolved']] }, { name: 'note', label: 'Note' }]}
          onSubmit={async v => { await api(`/complaints/${c.id}`, v, 'PATCH'); reload(); reloadStats() }} />])} />
    <section><h2>Add shop</h2>
      <Form submit="Add shop" fields={[{ name: 'code', label: 'Code' }, { name: 'name', label: 'Name' }, { name: 'area', label: 'Area' }]}
        onSubmit={async v => { await api('/shops', v); reloadShops(); reloadStats() }} />
    </section>
    <section><h2>Add user</h2>
      <Form submit="Add user" fields={[{ name: 'username', label: 'Username / card no.' }, { name: 'password', label: 'Password (8+)', type: 'password' },
        { name: 'fullName', label: 'Full name' }, { name: 'role', label: 'Role', options: [['CARDHOLDER', 'Cardholder'], ['SHOPKEEPER', 'Shopkeeper']] }, shopField]}
        onSubmit={v => api('/users', v)} />
    </section>
  </>)
}
