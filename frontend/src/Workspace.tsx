import {useEffect,useState,useRef,FormEvent} from 'react'
import {Sparkles,History as HistoryIcon,Check,CalendarClock} from 'lucide-react'
import {api,draft,draftKey,Entry,History,Lead,Review,local,money,when,label,toInstant} from './api'

function Fields({data,update}:{data:Review,update:(values:Partial<Review>)=>void}){
  return <>
    <label>Summary<input maxLength={200} value={data.summary} onChange={e=>update({summary:e.target.value})}/></label>
    <label>Next action<input maxLength={240} value={data.nextAction} onChange={e=>update({nextAction:e.target.value})}/></label>
    <label>Interest<select value={data.interest} onChange={e=>update({interest:e.target.value})}>
      <option value="">Unspecified</option><option>HOT</option><option>WARM</option><option>COLD</option>
    </select></label>
  </>
}

export function Workspace({lead:l,saved,mode,reload}:{lead:Lead,saved:()=>void,mode:string,reload:()=>void}){
  const path='/api/leads/'+l.id+'/calls'
  const key=draftKey(l.id)
  const [form,set]=useState(()=>draft(l))
  const [events,history]=useState<History[]>()
  const [error,warn]=useState('')
  const [retry,refresh]=useState(0)
  const [saving,busy]=useState(false)
  const [review,suggest]=useState<Review>()
  const [ai,message]=useState('')

  const generation=useRef(0)
  const closed=form.optedOut||form.outcome==='NOT_INTERESTED'
  useEffect(()=>{
    let active=true
    api<{history:History[]}>('/api/leads/'+l.id).then(rows=>{if(active)history(rows.history)}).catch(()=>warn('Could not load history.'))
    return ()=>{active=false;generation.current++}
  },[path,l.version,retry])
  function change(values:Partial<Entry>){
    if(values.rawNotes!==undefined){generation.current++;suggest(undefined);message('')}
    const next={...form,...values,requestId:crypto.randomUUID()}
    set(next)
    warn('')
    sessionStorage.setItem(key,JSON.stringify(next))
  }
  async function generate(){
    const seq=++generation.current
    message('Reviewing…')
    try{
      const r=await api<Review>('/api/ai/suggest',{rawNotes:form.rawNotes})
      if(seq!==generation.current)return
      suggest({summary:r.summary??'',interest:r.interest??'',nextAction:r.nextAction??'',followUpAt:local(r.followUpAt)})
      message('')
    }catch{
      if(seq===generation.current)message('AI unavailable. Retry or save manually.')
    }
  }
  async function submit(e:FormEvent){
    e.preventDefault()
    if(saving)return
    const due=closed?'':form.followUpAt
    if(!closed && form.outcome==='CALL_BACK' && !due)return warn('Choose a future callback time in IST.')
    if(due && due<=local(new Date().toISOString()))return warn('Follow-up must be in a future minute.')
    if(!form.rawNotes.trim()&&form.outcome!=='NO_ANSWER')return warn('Enter a call note.')
    busy(true)
    try{
      await api(path,{...form,interest:form.interest||null,summary:form.summary||null,
        nextAction:form.nextAction||null,followUpAt:toInstant(due)})
      sessionStorage.removeItem(key)
      generation.current++
      saved()
    }catch(e){
      busy(false)
      warn(String(e)==='Error: 409'?'This lead changed. Reload and check history before retrying.':'Could not save. Check the date and retry.')
    }
  }
  return <div className="space-y-4">
    <div className="panel identity">
      <div className="flex flex-wrap justify-between gap-2">
        <div><small className="eyebrow">{l.bucket} · {l.reason}</small><h1>{l.name}</h1></div>
        <div><small>Loan amount</small><h2>{money.format(l.amountInr)}</h2></div>
      </div>
      <div className="details">
        <span>{l.maskedPhone}</span><span>{l.source}</span><span className="capitalize">{label(l.status)} {l.interest}</span>
        <span className="flex gap-2 items-center"><CalendarClock size={16}/>Follow-up · {when(l.followUpAt)}</span>
      </div>
    </div>
    {error&&<div role="alert">{error}<button onClick={()=>{reload();refresh(retry+1);warn('')}}>Reload for review</button></div>}
    <div className="columns">
      {l.bucket==='EXCLUDED'?<div className="panel">Further calls blocked · {l.reason}</div>:
      <form className="panel" onSubmit={submit}><fieldset disabled={saving} className="space-y-4">
        <h2>Log a call</h2>
        {form.version!==l.version&&<div role="alert">Draft predates this lead update. Review history.
          <button type="button" onClick={()=>{if(confirm('Discard these unsaved changes?')){sessionStorage.removeItem(key);set(draft(l))}}}>Discard draft</button></div>}
        <label>Outcome<select value={form.outcome} onChange={e=>change({outcome:e.target.value})}>
          <option value="ANSWERED">Answered</option><option value="NO_ANSWER">No answer</option>
          <option value="CALL_BACK">Call back</option><option value="NOT_INTERESTED">Not interested</option>
        </select></label>
        <label>Call notes<textarea required={form.outcome!=='NO_ANSWER'} rows={5} maxLength={4000} placeholder="What did the lead say?"
          value={form.rawNotes} onChange={e=>change({rawNotes:e.target.value})}/></label>
        {!closed&&<label>Follow-up · IST<input type="datetime-local" value={form.followUpAt}
          onChange={e=>change({followUpAt:e.target.value})}/></label>}
        <label className="flex gap-2"><input type="checkbox" checked={form.optedOut}
          onChange={e=>change({optedOut:e.target.checked})}/>Requested no more calls</label>
        {closed&&<p>Saving will clear the schedule and block future calls.</p>}
        <details open={!!(form.summary||form.nextAction||form.interest)}>
          <summary>Summary, next action & interest</summary>
          <div className="mt-3 space-y-3"><Fields data={form} update={change}/></div>
        </details>
        <button className="primary w-full" disabled={form.version!==l.version}><Check size={17}/>{saving?'Saving…':error.startsWith('Could not save')?'Retry save':ai.startsWith('AI unavailable')?'Save manually':'Save call'}</button>
      </fieldset></form>}
      <div className="space-y-4">
        {l.bucket!=='EXCLUDED'&&<div className="panel ai space-y-3">
          <h2><Sparkles size={18}/> AI review</h2>
          {mode==='mock'&&<b>Mock AI · fixed demo response</b>}
          {mode==='manual'?<p>Manual mode · Gemini is off. You can save calls without AI.</p>:<>
          {review?<>
            <Fields data={review} update={v=>suggest({...review,...v})}/>
            {!closed&&<label>Suggested time · IST<input type="datetime-local" value={review.followUpAt}
              onChange={e=>suggest({...review,followUpAt:e.target.value})}/></label>}
            <div className="flex gap-2"><button className="primary" onClick={()=>{
              if(!closed&&review.followUpAt&&form.followUpAt&&review.followUpAt!==form.followUpAt
                &&!confirm('Replace your manual follow-up with this suggestion?'))return
              change({summary:review.summary||form.summary,interest:review.interest||form.interest,
                nextAction:review.nextAction||form.nextAction,followUpAt:closed?'':review.followUpAt||form.followUpAt})
              suggest(undefined)
            }}>Apply suggestions</button><button onClick={()=>suggest(undefined)}>Discard</button></div>
          </>:<>
            <p>{ai||'Review the draft before applying it. You can save without AI.'}</p>
            <button className="outline" disabled={!form.rawNotes.trim()||ai==='Reviewing…'} onClick={generate}>{ai?'Retry':'Generate draft'}</button>
          </>}</>}
        </div>}
        <div className="panel"><h2><HistoryIcon size={18}/> Call history</h2>
          {!events&&!error&&<p>Loading history…</p>}
          {events?.length===0&&<p className="mt-4">No calls yet.</p>}
          {events?.map(c=><article key={c.id}><small>{when(c.calledAt)}</small>
            <b className="capitalize">{label(c.outcome)} {c.interest} {c.optedOut&&'· Opted out'}</b>
            <p className="whitespace-pre-wrap">{c.rawNotes}</p>
            {c.summary&&<p>Summary · {c.summary}</p>}{c.nextAction&&<p>Next · {c.nextAction}</p>}
            {c.followUpAt&&<small>Follow-up · {when(c.followUpAt)}</small>}
          </article>)}
        </div>
      </div>
    </div>
  </div>
}
