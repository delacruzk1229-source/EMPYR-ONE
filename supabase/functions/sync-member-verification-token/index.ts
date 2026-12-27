import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";
const PID="gen-lang-client-0921431379", ISS=`https://securetoken.google.com/${PID}`;
const JWKS=createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const C={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS","Content-Type":"application/json"};
const json=(b:unknown,s=200)=>new Response(JSON.stringify(b),{status:s,headers:C});
Deno.serve(async(req:Request)=>{
 if(req.method==="OPTIONS")return new Response("ok",{headers:C});
 if(req.method!=="POST")return json({error:"Method not allowed"},405);
 try{
  const m=(req.headers.get("Authorization")??"").match(/^Bearer\s+(.+)$/i);if(!m)return json({error:"Firebase sign-in required"},401);
  const {payload}=await jwtVerify(m[1],JWKS,{issuer:ISS,audience:PID});
  const caller=typeof payload.sub==="string"?payload.sub:"";if(!caller)return json({error:"Invalid Firebase identity"},401);
  const body=await req.json().catch(()=>null);const target=typeof body?.targetUid==="string"?body.targetUid.trim():"";
  if(!target||target.length>128)return json({error:"Invalid target member"},400);
  const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!key)return json({error:"Server credentials are not configured"},500);
  if(caller!==target){
   const a=await fetch(`${url}/rest/v1/admins?user_id=eq.${encodeURIComponent(caller)}&select=user_id&limit=1`,{headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}});
   if(!a.ok)return json({error:"Administrator authorization could not be verified"},502);
   const admins=await a.json();if(!Array.isArray(admins)||admins.length===0)return json({error:"Cannot sync another member's verification token"},403);
  }
  const rpc=await fetch(`${url}/rest/v1/rpc/ensure_empyr_verification_token`,{method:"POST",
   headers:{apikey:key,Authorization:`Bearer ${key}`,"Content-Type":"application/json","Content-Profile":"public","Accept-Profile":"public"},
   body:JSON.stringify({p_user_id:target})});
  const result=await rpc.json().catch(()=>null);
  if(!rpc.ok||result?.ok!==true||typeof result?.token!=="string")return json({error:"Verification token could not be synchronized"},502);
  return json({ok:true,token:result.token});
 }catch(e){console.error("Verification token sync rejected",e instanceof Error?e.message:"unknown");return json({error:"Verification token request could not be verified"},401);}
});