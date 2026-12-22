export type Lead = {
  id:number; version:number; name:string; source:string; maskedPhone:string; status:string
  amountInr:number; followUpAt:string|null; bucket:string; reason:string; interest:string|null
}
export type Queue = {serverNow:string; recommendedId:number|null; leads:Lead[]}
export type Review = {summary:string; nextAction:string; interest:string; followUpAt:string}
export type Entry = Review & {
  rawNotes:string; outcome:string; optedOut:boolean; version:number; requestId:string
}
export type History = Entry & {calledAt:string; id:number}

export const money = new Intl.NumberFormat('en-IN',{style:'currency',currency:'INR',maximumFractionDigits:0})
const format = new Intl.DateTimeFormat('en-IN',{timeZone:'Asia/Kolkata',day:'numeric',month:'short',
  year:'numeric',hour:'numeric',minute:'2-digit',hour12:true})
export const when = (iso:string|null) => iso ? format.format(new Date(iso)) : 'None'
export const label = (s:string) => s.toLowerCase().replaceAll('_',' ')
export const local = (iso:string) => iso ? new Date(Date.parse(iso)+330*60000).toISOString().slice(0,16) : ''

export async function api<T>(path:string, body?:object):Promise<T> {
  const options:RequestInit = {credentials:'same-origin',cache:'no-store'}
  if(body){
    const token = await fetch('/api/csrf',{cache:'no-store'})
    if(!token.ok) throw Error('Token unavailable')
    options.method='POST'
    const csrf=await token.json()
    options.headers={[csrf.headerName]:csrf.token}
    if(body instanceof URLSearchParams) options.body=body
    else {
      options.headers['Content-Type']='application/json'
      options.body=JSON.stringify(body)
    }
  }
  const res = await fetch(path, options)
  if(!res.ok){
    if(path!='/api/login' && [401,403].includes(res.status)) window.dispatchEvent(new Event('expired'))
    throw Error(String(res.status))
  }
  return res.status===204 ? undefined as T : res.json()
}

export const toInstant = (time:string) => time ? time+':00+05:30' : null

export const draftKey = (id:number) => 'smartcall.'+id
export function draft(l:Lead):Entry {
  const stored = sessionStorage.getItem(draftKey(l.id))
  return stored ? JSON.parse(stored) : {version:l.version, requestId:crypto.randomUUID(),
    outcome:'ANSWERED',rawNotes:'',interest:'',summary:'',nextAction:'',optedOut:false,followUpAt:''}
}
