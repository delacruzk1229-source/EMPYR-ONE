import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";
const PID="gen-lang-client-0921431379",ISS=`https://securetoken.google.com/${PID}`;
const JWKS=createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const C={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS","Content-Type":"application/json"};
const json=(b:unknown,s=200)=>new Response(JSON.stringify(b),{status:s,headers:C});
function initials(name:string){const p=name.trim().split(/\s+/).filter(Boolean);return p.length<2?p[0]?.slice(0,2).toUpperCase()??"EM":(p[0][0]+p[p.length-1][0]).toUpperCase();}
Deno.serve(async(req:Request)=>{
 if(req.method==="OPTIONS")return new Response("ok",{headers:C});
 if(req.method!=="POST")return json({error:"Method not allowed"},405);
 try{
  const m=(req.headers.get("Authorization")??"").match(/^Bearer\s+(.+)$/i);if(!m)return json({error:"Firebase sign-in required"},401);
  const {payload}=await jwtVerify(m[1],JWKS,{issuer:ISS,audience:PID});
  const caller=typeof payload.sub==="string"?payload.sub:"";if(!caller)return json({error:"Invalid Firebase identity"},401);
  const body=await req.json().catch(()=>null);
  const field=typeof body?.field==="string"?body.field:"";
  const value=typeof body?.value==="string"?body.value.trim().slice(0,100):"";
  if(!["FULL_NAME","EMPYR_SCREEN_NAME"].includes(field)||value.length<2)return json({error:"Invalid name change"},400);
  const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!key)return json({error:"Server credentials are not configured"},500);
     const headers={apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"};
   const a=await fetch(`${url}/rest/v1/admins?user_id=eq.${encodeURIComponent(caller)}&select=user_id&limit=1`,{headers});
   if(!a.ok)return json({error:"Administrator authorization could not be verified"},502);
   const admins=await a.json();
   const p=await fetch(`${url}/rest/v1/member_profiles?user_id=eq.${encodeURIComponent(caller)}&select=role,membership_status,payload&limit=1`,{headers});
   if(!p.ok)return json({error:"Member profile lookup failed"},502);
   const rows=await p.json();const row=Array.isArray(rows)?rows[0]:null;const profile=row?.payload;
   if(!profile)return json({error:"Member profile has not been migrated to Supabase"},409);
   const isAdmin=(Array.isArray(admins)&&admins.length>0)||String(row?.role??"").toUpperCase()==="ADMIN";
   const position=String(profile.position??"").trim().toUpperCase();
   const status=String(row?.membership_status??profile.membershipStatus??"").trim().toUpperCase();
   const genericPositions=new Set(["","MEMBER","MEMBER CANDIDATE","PENDING","SUSPENDED"]);
   const positionHolder=!genericPositions.has(position)&&!new Set(["PENDING","SUSPENDED"]).has(status);
   if(!isAdmin&&!positionHolder)return json({error:"Administrator or eligible position-holder access required"},403);
   const current=field==="FULL_NAME"?(profile.fullName??""):(profile.empyrScreenName??"");
   if(current===value)return json({ok:true,unchanged:true});
   if(field==="FULL_NAME"&&profile.fullNameEditUsed===true&&!isAdmin&&!positionHolder)return json({error:"Your one-time Full Name edit has already been used"},409);
   const patch=field==="FULL_NAME"?{fullName:value,...(isAdmin||positionHolder?{}:{fullNameEditUsed:true})}:{empyrScreenName:value,displayName:value,avatarInitials:initials(value)};
const rpc=field==="EMPYR_SCREEN_NAME"
   ? await fetch(`${url}/rest/v1/rpc/sync_empyr_profile_name`,{method:"POST",
       headers:{apikey:key,Authorization:`Bearer ${key}`,"Content-Type":"application/json","Content-Profile":"public","Accept-Profile":"public"},
       body:JSON.stringify({p_user_id:caller,p_screen_name:value,p_initials:initials(value)})})
   : await fetch(`${url}/rest/v1/rpc/sync_empyr_profile`,{method:"POST",
       headers:{apikey:key,Authorization:`Bearer ${key}`,"Content-Type":"application/json","Content-Profile":"public","Accept-Profile":"public"},
       body:JSON.stringify({p_user_id:caller,p_profile:patch})});
  const result=await rpc.json().catch(()=>null);
  if(!rpc.ok||result?.ok!==true)return json({error:"Member name could not be updated"},502);
  return json({ok:true,updated:result.updated??{}});
 }catch(e){console.error("Admin name update rejected",e instanceof Error?e.message:"unknown");return json({error:"Request could not be verified"},401);}
});