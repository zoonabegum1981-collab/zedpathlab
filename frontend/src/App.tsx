import { FormEvent, useEffect, useState } from 'react';
import { Activity, ClipboardList, FlaskConical, LayoutDashboard, LogOut, Microscope, Plus, Settings, Users, X, Wallet, ShieldCheck } from 'lucide-react';
import CataloguePage from './CataloguePage';
import OrdersPage from './OrdersPage';
import SpecimensPage from './SpecimensPage';
import ResultsPage from './ResultsPage';

const API = import.meta.env.VITE_API_BASE_URL || 'http://localhost:8080';
const nav = [['Dashboard',LayoutDashboard],['Patients',Users],['Bookings & Worklist',ClipboardList],['Specimens',FlaskConical],['Results',Activity],['Test Catalogue',Microscope],['Billing',Wallet],['Licensing',ShieldCheck],['Settings',Settings]] as const;
type Patient={id:string;patientNumber:string;fullName:string;dateOfBirth:string|null;sexAtBirth:string|null;phoneE164:string|null;email:string|null;smsConsent:boolean;smsConsentAt:string|null;createdAt:string};
type Page<T>={content:T[];totalElements:number;totalPages:number;number:number};
type Session={accessToken:string;displayName:string};
export default function App(){
 const [session,setSession]=useState<Session|null>(()=>{const t=sessionStorage.getItem('zedpathlab_token');const n=sessionStorage.getItem('zedpathlab_name');return t?{accessToken:t,displayName:n||'User'}:null});
 const [page,setPage]=useState('Dashboard');const [patients,setPatients]=useState<Patient[]>([]);const [total,setTotal]=useState(0);const [loading,setLoading]=useState(false);const [error,setError]=useState('');const [showCreate,setShowCreate]=useState(false);
 async function loadPatients(){if(!session)return;setLoading(true);setError('');try{const r=await fetch(API+'/api/patients?page=0&size=50',{headers:{Authorization:'Bearer '+session.accessToken}});if(r.status===401){logout();throw new Error('Your session expired. Please sign in again.');}if(!r.ok)throw new Error('Could not load patients. Check that the API is running.');const data:Page<Patient>=await r.json();setPatients(data.content);setTotal(data.totalElements);}catch(e){setError(e instanceof Error?e.message:'Network error');}finally{setLoading(false);}}
 useEffect(()=>{if(session&&page==='Patients')void loadPatients();},[session,page]);
 function logout(){sessionStorage.removeItem('zedpathlab_token');sessionStorage.removeItem('zedpathlab_name');setSession(null);setPatients([]);}
 if(!session)return <Login onLogin={s=>{sessionStorage.setItem('zedpathlab_token',s.accessToken);sessionStorage.setItem('zedpathlab_name',s.displayName);setSession(s);}}/>;
 const active=nav.find(([label])=>label===page);
 return <div className="shell"><aside className="sidebar"><div className="brand"><div className="mark">Z</div><div><b>ZedPathLab</b><small>BY ZEDCOM SOLUTIONS</small></div></div><div className="lab">● &nbsp; Laboratory workspace <span>⌄</span></div><p className="cap">WORKSPACE</p><nav>{nav.map(([label,Icon])=><button className={page===label?'item active':'item'} onClick={()=>setPage(label)} key={label}><Icon size={18}/>{label}</button>)}</nav><div className="user"><div className="avatar">ZA</div><div><b>{session.displayName}</b><small>Signed in</small></div><button className="logout" title="Sign out" onClick={logout}><LogOut size={16}/></button></div></aside><main><header><div><span>Workspace</span>　/　<b>{page}</b></div><div className="right">● API connected　 <span>Help & support</span><div className="avatar">ZA</div></div></header><section className="page">
 {page==='Dashboard'?<><div className="welcome"><div><label>LABORATORY OVERVIEW</label><h1>Welcome, {session.displayName}</h1><p>Your laboratory workspace at a glance.</p></div><button onClick={()=>setPage('Patients')}>Patients directory →</button></div><div className="notice"><b>i</b><div><strong>ZedPathLab development workspace</strong><p>Clinical modules are being implemented incrementally. Use test data only until production release validation is complete.</p></div></div><div className="section"><div><h2>Today at a glance</h2><p>Operational metrics will populate as workflow modules are connected.</p></div><small>TODAY</small></div><div className="metrics">{[['Patients registered','Open the patient directory'],['Bookings today','Order workflow in development'],['Pending specimens','Specimen workflow in development'],['Reports to authorize','Result workflow in development']].map(([title,sub],i)=><article key={title}><span>{title}</span><strong>{i===0?total:'—'}</strong><small>{sub}</small></article>)}</div><div className="panels"><article><h3>Recent activity</h3><p>Audit-backed events from your workspace</p><div className="empty"><Activity/><b>Activity feed in development</b><small>Bookings, specimen updates and report actions will appear here.</small></div></article><article><h3>Quick access</h3><p>Available workspace module</p><button className="quick action" onClick={()=>setPage('Patients')}><span>＋</span>Open patient directory<b>→</b></button></article></div></> :page==='Test Catalogue'?<CataloguePage token={session.accessToken}/>:page==='Bookings & Worklist'?<OrdersPage token={session.accessToken}/>:page==='Specimens'?<SpecimensPage token={session.accessToken}/>:page==='Results'?<ResultsPage token={session.accessToken}/>:page==='Billing'?<BillingPage token={session.accessToken}/>:page==='Licensing'?<LicensingPage token={session.accessToken}/>:page==='Settings'?<MfaSettingsPage token={session.accessToken} onSession={s=>{sessionStorage.setItem('zedpathlab_token',s.accessToken);sessionStorage.setItem('zedpathlab_name',s.displayName);setSession(s);}}/>:page==='Patients'?<><div className="welcome"><div><label>REGISTRY</label><h1>Patients</h1><p>Patient records belonging to your authenticated laboratory.</p></div><button onClick={()=>setShowCreate(true)}><Plus size={15}/> Register patient</button></div>{error&&<div className="error">{error}</div>}<div className="panel-table"><div className="table-head"><div><b>Patient directory</b><small>{total} records</small></div><button onClick={()=>void loadPatients()}>Refresh</button></div>{loading?<p className="empty-msg">Loading patient records…</p>:patients.length===0?<p className="empty-msg">No patient records found. Register the first patient to get started.</p>:<div className="table-scroll"><table><thead><tr><th>Patient ID</th><th>Patient name</th><th>Date of birth</th><th>Phone</th><th>Email</th></tr></thead><tbody>{patients.map(p=><tr key={p.id}><td>{p.patientNumber}</td><td><b>{p.fullName}</b></td><td>{p.dateOfBirth||'—'}</td><td>{p.phoneE164||'—'}</td><td>{p.email||'—'}</td></tr>)}</tbody></table></div>}</div></>:<><div className="welcome"><div><label>WORKSPACE MODULE</label><h1>{active?.[0]||page}</h1><p>This module is scheduled for a later implementation phase.</p></div></div><div className="notice"><b>i</b><div><strong>Module not yet enabled</strong><p>Bookings, specimens, results, catalogue, and administration will be connected in upcoming development milestones.</p></div></div></>}
 <footer>© {new Date().getFullYear()} ZEDCOM Solutions · ZedPathLab <span>Secure laboratory operations</span></footer></section></main>
 {showCreate&&<PatientModal token={session.accessToken} onClose={()=>setShowCreate(false)} onCreated={()=>{setShowCreate(false);void loadPatients();}}/>}</div>;
}
function MfaSettingsPage({token,onSession}:{token:string;onSession:(s:Session)=>void}){
 const [secret,setSecret]=useState('');const [uri,setUri]=useState('');const [code,setCode]=useState('');const [password,setPassword]=useState('');
 const [codes,setCodes]=useState<string[]>([]);const [error,setError]=useState('');const [message,setMessage]=useState('');const [busy,setBusy]=useState(false);
 async function start(){
  if(!password){setError('Enter your current password before starting MFA enrollment.');return;}
  setBusy(true);setError('');setMessage('');
  try{const r=await fetch(API+'/api/auth/mfa/enrollment/start',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({password})});
   const data=await r.json().catch(()=>({}));if(!r.ok)throw new Error(data.error||'MFA enrollment is unavailable. The server-side feature flag may still be disabled.');
   setSecret(data.secret);setUri(data.provisioningUri);setCodes([]);
  }catch(e){setError(e instanceof Error?e.message:'Unable to start enrollment');}finally{setBusy(false);}
 }
 async function confirm(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');setMessage('');
  try{const r=await fetch(API+'/api/auth/mfa/enrollment/confirm',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({code})});
   const data=await r.json().catch(()=>({}));if(!r.ok)throw new Error(data.error||'Authenticator verification failed.');
   setCodes(data.recoveryCodes||[]);if(data.accessToken)onSession(data);setSecret('');setUri('');setCode('');setMessage('Multi-factor authentication is enabled. Save these recovery codes now.');
  }catch(e){setError(e instanceof Error?e.message:'Unable to verify authenticator');}finally{setBusy(false);}
 }
 return <><div className="welcome"><div><label>ACCOUNT SECURITY</label><h1>Multi-factor authentication</h1><p>Enroll an authenticator app and generate one-time recovery codes.</p></div><label>Confirm current password<input type="password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="Current password"/></label><button onClick={()=>void start()} disabled={busy}>Start enrollment</button></div>
 {error&&<div className="error">{error}</div>}{message&&<div className="notice"><b>✓</b><div><strong>{message}</strong></div></div>}
 {secret&&<form className="billing-create" onSubmit={confirm}><div className="billing-title"><b>Verify authenticator</b><small>Add this account to your authenticator app, then enter the current six-digit code.</small></div><label>Secret key</label><code className="mfa-secret">{secret}</code><label>Provisioning URI</label><a href={uri}>{uri}</a><label>Six-digit code<input required inputMode="numeric" autoComplete="one-time-code" value={code} onChange={e=>setCode(e.target.value)} placeholder="000000"/></label><button disabled={busy}>{busy?'Verifying…':'Verify and enable MFA'}</button></form>}
 {codes.length>0&&<article className="invoice-card"><b>Recovery codes — shown once</b><p>Store these securely. Each code works only once.</p><div className="recovery-codes">{codes.map(x=><code key={x}>{x}</code>)}</div></article>}
 {!secret&&codes.length===0&&<div className="notice"><b>i</b><div><strong>Enrollment status is not yet displayed</strong><p>Use Start enrollment to begin. The server will confirm whether MFA is available and require verification before activation.</p></div></div>}
 </>;
}
function Login({onLogin}:{onLogin:(s:Session)=>void}){
 const [tenantId,setTenantId]=useState('');const [email,setEmail]=useState('');const [password,setPassword]=useState('');
 const [error,setError]=useState('');const [busy,setBusy]=useState(false);
 const [stage,setStage]=useState<'login'|'challenge'|'setup'|'recovery'|'resetConfirm'>('login');
 const [challengeToken,setChallengeToken]=useState('');const [code,setCode]=useState('');
 const [secret,setSecret]=useState('');const [provisioningUri,setProvisioningUri]=useState('');
 const [pendingSession,setPendingSession]=useState<Session|null>(null);const [recoveryCodes,setRecoveryCodes]=useState<string[]>([]);const [recoveryPurpose,setRecoveryPurpose]=useState<'password'|'verification'>('password');const [recoveryToken,setRecoveryToken]=useState('');const [newPassword,setNewPassword]=useState('');const [recoveryMessage,setRecoveryMessage]=useState('');
 async function post(path:string,body:unknown){
  const r=await fetch(API+path,{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify(body)});
  const data=await r.json().catch(()=>({}));
  if(!r.ok)throw new Error(typeof data.error==='string'?data.error:'Authentication step failed.');
  return data;
 }
 async function submit(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');
  try{
   const data=await post('/api/auth/login',{tenantId,email,password});
   if(data.mfaRequired||data.mfaSetupRequired){
    setChallengeToken(data.challengeToken);
    if(data.mfaSetupRequired){
     const setup=await post('/api/auth/mfa/setup/start',{challengeToken:data.challengeToken});
     setSecret(setup.secret);setProvisioningUri(setup.provisioningUri);setStage('setup');
    }else setStage('challenge');
   }else onLogin(data);
  }catch(e){setError(e instanceof Error?e.message:'Unable to connect to the API');}
  finally{setBusy(false);}
 }
 async function verify(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');
  try{const data=await post('/api/auth/mfa/challenge',{challengeToken,code});onLogin(data);}
  catch(e){setError(e instanceof Error?e.message:'Authenticator verification failed');}
  finally{setBusy(false);}
 }
 async function requestRecovery(kind:'password'|'verification'){
  if(!tenantId||!email){setError('Enter your laboratory tenant ID and account email first.');return;}
  setBusy(true);setError('');setRecoveryMessage('');
  try{
   const route=kind==='password'?'/api/auth/recovery/password/request':'/api/auth/recovery/verification/request';
   const data=await post(route,{tenantId,email});
   setRecoveryPurpose(kind);setRecoveryMessage(data.message||'If eligible, instructions will be sent to the registered email address.');setStage('resetConfirm');
  }catch(e){setError(e instanceof Error?e.message:'Recovery request failed.');}
  finally{setBusy(false);}
 }
 async function confirmRecovery(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');
  try{
   const route=recoveryPurpose==='password'?'/api/auth/recovery/password/reset':'/api/auth/recovery/verification/confirm';
   const body=recoveryPurpose==='password'?{token:recoveryToken,newPassword}:{token:recoveryToken};
   await post(route,body);setStage('login');setPassword('');setRecoveryToken('');setNewPassword('');setRecoveryMessage('Account recovery step completed. You can sign in now.');
  }catch(e){setError(e instanceof Error?e.message:'Recovery token could not be accepted.');}
  finally{setBusy(false);}
 }
 async function confirmSetup(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');
  try{
   const data=await post('/api/auth/mfa/setup/confirm',{challengeToken,code});
   setPendingSession(data);setRecoveryCodes(data.recoveryCodes||[]);setStage('recovery');setCode('');
  }catch(e){setError(e instanceof Error?e.message:'MFA enrollment failed');}
  finally{setBusy(false);}
 }
 return <div className="login-screen"><form className="login-card" onSubmit={stage==='login'?submit:stage==='challenge'?verify:stage==='setup'?confirmSetup:stage==='resetConfirm'?confirmRecovery:e=>e.preventDefault()}>
  <div className="login-brand"><div className="mark">Z</div><div><b>ZedPathLab</b><small>ZEDCOM SOLUTIONS</small></div></div>
  {stage==='login'?<><h1>Sign in to your lab</h1><p>Use your provisioned laboratory account.</p>{error&&<div className="error">{error}</div>}<label>Laboratory tenant ID</label><input required value={tenantId} onChange={e=>setTenantId(e.target.value)} placeholder="Tenant UUID"/><label>Email address</label><input required type="email" value={email} onChange={e=>setEmail(e.target.value)} placeholder="name@laboratory.com"/><label>Password</label><input required type="password" value={password} onChange={e=>setPassword(e.target.value)} placeholder="Your password"/><button disabled={busy}>{busy?'Signing in…':'Sign in securely'}</button><small>Accounts must be provisioned by an administrator. No self-registration is available.</small><div className="login-recovery"><button type="button" onClick={()=>void requestRecovery('password')} disabled={busy}>Forgot password?</button><button type="button" onClick={()=>void requestRecovery('verification')} disabled={busy}>Verify account email</button></div>{recoveryMessage&&<small>{recoveryMessage}</small>}</>
  :stage==='challenge'?<><h1>Two-step verification</h1><p>Enter the six-digit code from your authenticator app, or a one-time recovery code.</p>{error&&<div className="error">{error}</div>}<label>Authenticator or recovery code</label><input required autoComplete="one-time-code" value={code} onChange={e=>setCode(e.target.value)} placeholder="000000"/><button disabled={busy}>{busy?'Verifying…':'Verify and continue'}</button><small>This sign-in challenge expires after five minutes. Failed attempts are rate-limited.</small></>
  :stage==='setup'?<><h1>Set up two-step verification</h1><p>Scan this provisioning link with an authenticator app, or enter the secret manually.</p>{error&&<div className="error">{error}</div>}<label>Authenticator secret</label><code className="mfa-secret">{secret}</code><label>Provisioning URI</label><a href={provisioningUri}>{provisioningUri}</a><label>Enter the six-digit code</label><input required inputMode="numeric" autoComplete="one-time-code" value={code} onChange={e=>setCode(e.target.value)} placeholder="000000"/><button disabled={busy}>{busy?'Verifying enrollment…':'Verify and enable MFA'}</button><small>MFA is enabled only after the authenticator code is verified.</small></>
  :stage==='resetConfirm'?<><h1>{recoveryPurpose==='password'?'Reset your password':'Verify your email'}</h1><p>{recoveryPurpose==='password'?'Enter the one-time token sent to your registered email and choose a new password.':'Enter the one-time email verification token sent to your registered address.'}</p>{error&&<div className="error">{error}</div>}{recoveryMessage&&<small>{recoveryMessage}</small>}<label>Email security token</label><input required value={recoveryToken} onChange={e=>setRecoveryToken(e.target.value)} placeholder="Paste one-time token"/>{recoveryPurpose==='password'&&<><label>New password (at least 12 characters)</label><input required type="password" minLength={12} maxLength={128} autoComplete="new-password" value={newPassword} onChange={e=>setNewPassword(e.target.value)} placeholder="Choose a strong new password"/></>}<button disabled={busy}>{busy?'Confirming…':recoveryPurpose==='password'?'Reset password':'Verify email'}</button><button type="button" className="secondary" onClick={()=>setStage('login')}>Back to sign in</button></>:<><h1>Save your recovery codes</h1><p>These codes are shown once. Store them securely and do not share them.</p><div className="recovery-codes">{recoveryCodes.map(c=><code key={c}>{c}</code>)}</div><button type="button" disabled={!pendingSession} onClick={()=>pendingSession&&onLogin(pendingSession)}>I have saved my codes — continue</button><small>Each recovery code can be used once. You cannot view them again after leaving this screen.</small></>}
 </form></div>;
}
function PatientModal({token,onClose,onCreated}:{token:string;onClose:()=>void;onCreated:()=>void}){
 const [form,setForm]=useState({patientNumber:'',fullName:'',dateOfBirth:'',sexAtBirth:'',phoneE164:'',email:'',smsConsent:false});const [error,setError]=useState('');const [busy,setBusy]=useState(false);
 function change(k:'patientNumber'|'fullName'|'dateOfBirth'|'sexAtBirth'|'phoneE164'|'email',v:string){setForm(f=>({...f,[k]:v}));}
 async function submit(e:FormEvent){e.preventDefault();setBusy(true);setError('');try{const r=await fetch(API+'/api/patients',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({...form,dateOfBirth:form.dateOfBirth||null,sexAtBirth:form.sexAtBirth||null,phoneE164:form.phoneE164||null,email:form.email||null})});if(r.status===409)throw new Error('That patient number already exists in this laboratory.');if(!r.ok)throw new Error('Patient could not be saved. Check the submitted details.');onCreated();}catch(e){setError(e instanceof Error?e.message:'Network error');}finally{setBusy(false);}}
 return <div className="modal-backdrop"><form className="modal" onSubmit={submit}><div className="modal-head"><div><h2>Register patient</h2><p>Create a new patient record in this laboratory.</p></div><button type="button" className="icon-button" onClick={onClose}><X size={18}/></button></div>{error&&<div className="error">{error}</div>}<div className="form-grid"><label>Patient number *<input required maxLength={40} value={form.patientNumber} onChange={e=>change('patientNumber',e.target.value)}/></label><label>Full name *<input required maxLength={180} value={form.fullName} onChange={e=>change('fullName',e.target.value)}/></label><label>Date of birth<input type="date" value={form.dateOfBirth} onChange={e=>change('dateOfBirth',e.target.value)}/></label><label>Sex at birth<input maxLength={30} value={form.sexAtBirth} onChange={e=>change('sexAtBirth',e.target.value)} placeholder="Optional"/></label><label>Phone (E.164)<input value={form.phoneE164} onChange={e=>change('phoneE164',e.target.value)} placeholder="+919900000000"/></label><label>Email<input type="email" value={form.email} onChange={e=>change('email',e.target.value)}/></label></div><label className="consent"><input type="checkbox" checked={form.smsConsent} onChange={e=>setForm(f=>({...f,smsConsent:e.target.checked}))}/> Patient has explicitly consented to receive SMS status updates.</label><div className="modal-actions"><button type="button" className="secondary" onClick={onClose}>Cancel</button><button disabled={busy}>{busy?'Saving…':'Save patient'}</button></div></form></div>;
}


type InvoiceItem={id:string;description:string;quantity:number;unitPrice:number;lineTotal:number};
type Invoice={id:string;invoiceNumber:string;patientId:string;orderId:string|null;status:string;currency:string;subtotal:number;taxAmount:number;totalAmount:number;paidAmount:number;createdAt:string;issuedAt:string|null;items:InvoiceItem[]};
function BillingPage({token}:{token:string}){
 const [invoices,setInvoices]=useState<Invoice[]>([]);
 const [patients,setPatients]=useState<Patient[]>([]);
 const [busy,setBusy]=useState(false);
 const [error,setError]=useState('');
 const [form,setForm]=useState({patientId:'',invoiceNumber:'',description:'Laboratory services',quantity:'1',unitPrice:'0',taxRate:'0'});
 const [payments,setPayments]=useState<Record<string,{amount:string;method:string}>>({});
 async function load(){
  setBusy(true);setError('');
  try{
   const headers={Authorization:'Bearer '+token};
   const [ir,pr]=await Promise.all([fetch(API+'/api/billing/invoices',{headers}),fetch(API+'/api/patients?page=0&size=100',{headers})]);
   if(!ir.ok)throw new Error(ir.status===403?'Your account does not have billing read permission.':'Unable to load invoices.');
   if(!pr.ok)throw new Error('Unable to load patient list for billing.');
   const [iv,pv]=await Promise.all([ir.json(),pr.json()]);
   setInvoices(iv);setPatients(pv.content);
  }catch(e){setError(e instanceof Error?e.message:'Network error');}
  finally{setBusy(false);}
 }
 useEffect(()=>{void load();},[token]);
 async function create(e:FormEvent){
  e.preventDefault();setBusy(true);setError('');
  try{
   const r=await fetch(API+'/api/billing/invoices',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({patientId:form.patientId,invoiceNumber:form.invoiceNumber,currency:'INR',taxRate:Number(form.taxRate),items:[{description:form.description,quantity:Number(form.quantity),unitPrice:Number(form.unitPrice)}]})});
   if(!r.ok)throw new Error(r.status===403?'Your account does not have billing management permission.':'Invoice could not be created. Check the invoice number and amounts.');
   setForm(v=>({...v,invoiceNumber:''}));await load();
  }catch(e){setError(e instanceof Error?e.message:'Network error');}finally{setBusy(false);}
 }
 async function issue(id:string){
  setError('');
  try{const r=await fetch(API+'/api/billing/invoices/'+id+'/issue',{method:'POST',headers:{Authorization:'Bearer '+token}});if(!r.ok)throw new Error('Invoice could not be issued.');await load();}
  catch(e){setError(e instanceof Error?e.message:'Network error');}
 }
 async function pay(id:string){
  const p=payments[id];if(!p?.amount||Number(p.amount)<=0)return;
  setError('');
  try{const r=await fetch(API+'/api/billing/invoices/'+id+'/payments',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({amount:Number(p.amount),method:p.method})});if(!r.ok)throw new Error('Payment could not be recorded. Check the outstanding balance.');setPayments(v=>({...v,[id]:{...v[id],amount:''}}));await load();}
  catch(e){setError(e instanceof Error?e.message:'Network error');}
 }
 return <><div className="welcome"><div><label>FINANCE</label><h1>Billing & payments</h1><p>Create laboratory invoices and record payments against issued invoices.</p></div><button onClick={()=>void load()}>Refresh invoices</button></div>{error&&<div className="error">{error}</div>}<form className="billing-create" onSubmit={create}><div className="billing-title"><b>Create invoice</b><small>Invoices are created as drafts and must be issued before payments can be recorded.</small></div><div className="billing-form"><label>Patient<select required value={form.patientId} onChange={e=>setForm(v=>({...v,patientId:e.target.value}))}><option value="">Select patient</option>{patients.map(p=><option key={p.id} value={p.id}>{p.patientNumber} — {p.fullName}</option>)}</select></label><label>Invoice number<input required maxLength={50} value={form.invoiceNumber} onChange={e=>setForm(v=>({...v,invoiceNumber:e.target.value}))}/></label><label>Line description<input required maxLength={180} value={form.description} onChange={e=>setForm(v=>({...v,description:e.target.value}))}/></label><label>Quantity<input required type="number" min="0.01" step="0.01" value={form.quantity} onChange={e=>setForm(v=>({...v,quantity:e.target.value}))}/></label><label>Unit price (₹)<input required type="number" min="0" step="0.01" value={form.unitPrice} onChange={e=>setForm(v=>({...v,unitPrice:e.target.value}))}/></label><label>Tax rate (%)<input required type="number" min="0" max="100" step="0.01" value={form.taxRate} onChange={e=>setForm(v=>({...v,taxRate:e.target.value}))}/></label></div><div className="billing-submit"><button disabled={busy||!patients.length}>{busy?'Please wait…':'Create draft invoice'}</button></div></form><div className="invoice-heading"><div><h2>Invoices</h2><p>{invoices.length} recent invoices</p></div></div>{busy&&invoices.length===0?<p className="empty-msg">Loading invoices…</p>:invoices.length===0?<div className="panel-table"><p className="empty-msg">No invoices yet. Create a draft invoice above.</p></div>:<div className="invoice-list">{invoices.map(i=><article className="invoice-card" key={i.id}><div className="invoice-main"><div><b>{i.invoiceNumber}</b><small>{patients.find(p=>p.id===i.patientId)?.fullName||'Patient record'} · {new Date(i.createdAt).toLocaleDateString()}</small></div><span className={'invoice-status '+i.status.toLowerCase()}>{i.status.replace('_',' ')}</span></div><div className="invoice-items">{i.items.map(item=><div key={item.id}><span>{item.description} × {item.quantity}</span><b>{new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(item.lineTotal)}</b></div>)}</div><div className="invoice-totals"><span>Subtotal {new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(i.subtotal)} · Tax {new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(i.taxAmount)}</span><b>Total {new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(i.totalAmount)}</b><small>Paid {new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(i.paidAmount)} · Balance {new Intl.NumberFormat('en-IN',{style:'currency',currency:i.currency}).format(Math.max(0,i.totalAmount-i.paidAmount))}</small></div>{i.status==='DRAFT'?<div className="invoice-actions"><button onClick={()=>void issue(i.id)}>Issue invoice</button></div>:['ISSUED','PARTIALLY_PAID'].includes(i.status)?<div className="invoice-actions"><input aria-label="Payment amount" type="number" min="0.01" step="0.01" placeholder="Payment amount" value={payments[i.id]?.amount||''} onChange={e=>setPayments(v=>({...v,[i.id]:{amount:e.target.value,method:v[i.id]?.method||'CASH'}}))}/><select aria-label="Payment method" value={payments[i.id]?.method||'CASH'} onChange={e=>setPayments(v=>({...v,[i.id]:{amount:v[i.id]?.amount||'',method:e.target.value}}))}><option value="CASH">Cash</option><option value="CARD">Card</option><option value="BANK_TRANSFER">Bank transfer</option><option value="UPI">UPI</option><option value="OTHER">Other</option></select><button onClick={()=>void pay(i.id)}>Record payment</button></div>:null}</article>)}</div>}</>;
}


type LicenseRecord={id:string;plan:string;term:string;status:string;issuedAt:string;expiresAt:string|null;licenseKey:string};
function LicensingPage({token}:{token:string}){
 const [licenses,setLicenses]=useState<LicenseRecord[]>([]);
 const [plan,setPlan]=useState('STARTER');const [term,setTerm]=useState('TRIAL');
 const [error,setError]=useState('');const [busy,setBusy]=useState(false);
 async function load(){setBusy(true);setError('');try{const r=await fetch(API+'/api/admin/licenses',{headers:{Authorization:'Bearer '+token}});if(!r.ok)throw new Error(r.status===403?'Your account does not have license administration permission.':'Unable to load licenses.');setLicenses(await r.json());}catch(e){setError(e instanceof Error?e.message:'Network error');}finally{setBusy(false);}}
 useEffect(()=>{void load();},[token]);
 async function issue(e:FormEvent){e.preventDefault();setBusy(true);setError('');try{const r=await fetch(API+'/api/admin/licenses',{method:'POST',headers:{Authorization:'Bearer '+token,'Content-Type':'application/json'},body:JSON.stringify({plan,term})});if(!r.ok)throw new Error(r.status===403?'License administration permission required.':'License could not be issued. Confirm RSA signing keys are configured.');await load();}catch(e){setError(e instanceof Error?e.message:'Network error');}finally{setBusy(false);}}
 async function revoke(id:string){setError('');try{const r=await fetch(API+'/api/admin/licenses/'+id+'/revoke',{method:'POST',headers:{Authorization:'Bearer '+token}});if(!r.ok)throw new Error('License could not be revoked.');await load();}catch(e){setError(e instanceof Error?e.message:'Network error');}}
 async function copy(value:string){try{await navigator.clipboard.writeText(value);}catch{setError('Clipboard access is unavailable in this session.');}}
 return <><div className="welcome"><div><label>PRODUCT ADMINISTRATION</label><h1>License management</h1><p>Issue, review and revoke signed ZedPathLab licenses for this tenant.</p></div><button onClick={()=>void load()}>Refresh licenses</button></div>{error&&<div className="error">{error}</div>}<form className="billing-create" onSubmit={issue}><div className="billing-title"><b>Issue a license</b><small>RSA signing keys must be configured on the API server before issuing.</small></div><div className="license-form"><label>Plan<select value={plan} onChange={e=>setPlan(e.target.value)}><option value="STARTER">Starter</option><option value="PROFESSIONAL">Professional</option><option value="ENTERPRISE">Enterprise</option></select></label><label>Term<select value={term} onChange={e=>setTerm(e.target.value)}><option value="TRIAL">15-day trial</option><option value="MONTHLY">Monthly</option><option value="YEARLY">Yearly</option><option value="LIFETIME">Lifetime</option></select></label><button disabled={busy}>Issue signed license</button></div></form><div className="invoice-heading"><div><h2>Issued licenses</h2><p>{licenses.length} licenses for this tenant</p></div></div>{busy&&licenses.length===0?<p className="empty-msg">Loading licenses…</p>:licenses.length===0?<div className="panel-table"><p className="empty-msg">No licenses have been issued.</p></div>:<div className="invoice-list">{licenses.map(l=><article className="invoice-card" key={l.id}><div className="invoice-main"><div><b>{l.plan} · {l.term}</b><small>Issued {new Date(l.issuedAt).toLocaleString()} · Expires {l.expiresAt?new Date(l.expiresAt).toLocaleDateString():'Never'}</small></div><span className={'invoice-status '+l.status.toLowerCase()}>{l.status}</span></div><div className="license-key"><code>{l.licenseKey}</code><button onClick={()=>void copy(l.licenseKey)}>Copy key</button></div>{l.status==='ACTIVE'&&<div className="invoice-actions"><button className="danger" onClick={()=>void revoke(l.id)}>Revoke license</button></div>}</article>)}</div>}</>;
}
