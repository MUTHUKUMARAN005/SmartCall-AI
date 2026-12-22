import {useEffect,useState,useRef} from 'react'
import {createRoot} from 'react-dom/client'
import {PhoneCall,Search,LogOut,Clock3,ChevronRight,LockKeyhole} from 'lucide-react'
import {api,Lead,Queue,when} from './api'
import {Workspace} from './Workspace'
import './style.css'

const groups=['Ready','Scheduled','Excluded']
function App(){
  const [leads,setLeads]=useState<Lead[]|null>(null)
  const [loading,pending]=useState(true)
  const [recommended,recommend]=useState<number|null>(null)
  const [locked,lock]=useState(false)
  const [id,select]=useState<number>()
  const [group,filter]=useState(groups[0])
  const [query,search]=useState('')
  const [error,warn]=useState('')
  const [notice,notify]=useState('')
  const [mode,provider]=useState('manual')
  const latest=useRef(0)
  async function load(advance=false){
    const seq=++latest.current
    try{
      const {leads:rows,recommendedId}=await api<Queue>('/api/leads')
      if(seq!==latest.current)return
      recommend(recommendedId)
      setLeads(rows)
      if(advance){filter('Ready');search('');select(recommendedId??undefined)}
      warn('')
    }catch(e){
      if(String(e)!=='Error: 401')warn('Unable to refresh. Check your connection.')
    } finally {pending(false)}
  }
  useEffect(()=>{
    const expire=()=>{latest.current++;lock(true);notify('');warn('')}
    window.addEventListener('expired',expire)
    load()
    return ()=>window.removeEventListener('expired',expire)
  },[])
  useEffect(()=>{
    if(!leads||locked)return
    fetch('/api/ai/mode').then(r=>r.ok?r.text():'manual').then(provider).catch(()=>provider('manual'))
    const timer=setInterval(()=>load(),60000)
    return ()=>clearInterval(timer)
  },[!!leads,locked])
  const rows=leads?.filter(l=>l.bucket===group.toUpperCase() && l.name.toLowerCase().includes(query.trim().toLowerCase()))??[]
  const next=leads?.find(l=>l.id===recommended)
  const selected=leads?.find(l=>l.id===id)??rows[0]
  useEffect(()=>{if(selected && id===undefined)select(selected.id)},[selected?.id,id])
  const brand=<strong className="brand"><PhoneCall size={20}/>SmartCall</strong>
  const login=<main className="login"><form className="panel space-y-5" onSubmit={async e=>{
    e.preventDefault()
    const pin=new FormData(e.currentTarget).get('pin') as string
    try{
      await api('/api/login',new URLSearchParams({pin}))
      await api('/api/csrf')
      lock(false)
      history.replaceState(null,'','/')
      await load()
    }catch(e){warn(String(e)==='Error: 429'?'Too many attempts. Wait a minute.':'Could not sign in. Check your PIN.')}
  }}>{brand}<div><h1>Caller sign-in</h1><p>{leads?'Session expired. Sign in, review your form and retry.':'Enter your PIN to open the call list.'}</p></div>
    <label>PIN<input type="password" name="pin" inputMode="numeric" required autoComplete="current-password"/></label>
    {error&&<p role="alert">{error}</p>}<button className="primary w-full"><LockKeyhole size={16}/> Sign in</button>
  </form></main>
  if(loading)return <main className="login">Loading call list…</main>
  if(!leads)return login
  return <>
    {locked&&login}
    <div hidden={locked}>
    <header>{brand}<span className="grow">Finequs</span><Clock3 size={15}/> IST
      <button onClick={async()=>{
        if(Object.keys(sessionStorage).some(k=>k.startsWith('smartcall.'))&&!confirm('Sign out and discard unsaved drafts?'))return
        try{await api('/api/logout',{});
          Object.keys(sessionStorage).filter(k=>k.startsWith('smartcall.')).forEach(k=>sessionStorage.removeItem(k))
          location.replace('/')}
        catch{warn('Logout failed. Please retry.')}

      }}><LogOut size={16}/> Sign out</button>
    </header>
    <main className="dashboard">
      <aside className="panel queue">
        <div className="p-5 space-y-4"><div className="flex justify-between items-center"><h2>Call list</h2><small>{leads.length} leads</small></div>
          {next&&<button className="recommend" onClick={()=>{filter('Ready');search('');select(next.id)}}>
            <small>Recommended next</small><b>{next.name}</b><small>{next.reason}</small>
          </button>}
          <div className="relative"><Search className="absolute left-3 top-3" size={16}/>
            <input aria-label="Search leads" style={{paddingLeft:36}} placeholder="Search by name" value={query}
              onChange={e=>{search(e.target.value);select(undefined)}}/></div>
          <nav>{groups.map(g=><button key={g} aria-pressed={g===group} onClick={()=>{filter(g);select(undefined)}}>
            {g} {leads.filter(l=>l.bucket===g.toUpperCase()).length}</button>)}</nav>
        </div>
        <div className="list">{rows.map(l=><button key={l.id} aria-pressed={l.id===selected?.id}
          onClick={()=>{select(l.id);notify('')}}>
          <span className="avatar">{l.name.split(' ').map(n=>n[0]).join('')}</span>
          <span className="grow text-left"><b>{l.name}</b><small className={l.reason.startsWith('Overdue')?'late':''}>
            {l.bucket==='SCHEDULED'?when(l.followUpAt):l.reason}</small></span><ChevronRight size={16}/>
        </button>)}
        {!rows.length&&<p className="p-5">No matching leads.</p>}</div>
      </aside>
      <section>
        {error&&<p role="alert">{error}<button onClick={()=>load()}>Retry</button></p>}{notice&&<p role="status">{notice}</p>}
        {!leads.some(l=>l.bucket==='READY')&&<div className="panel mb-4"><h2>No calls due</h2>
          {leads.some(l=>l.bucket==='SCHEDULED')&&<p>Next scheduled · {when(leads.find(l=>l.bucket==='SCHEDULED')!.followUpAt)} IST</p>}</div>}
        {selected?<Workspace reload={()=>load()} mode={mode} key={selected.id+'-'+selected.version} lead={selected} saved={()=>{
          notify('Call saved for '+selected.name);load(true)
        }}/>:<div className="panel">No lead selected. Check the other lists.</div>}
      </section>
    </main></div>
  </>
}

createRoot(document.getElementById('root')!).render(<App/>)
