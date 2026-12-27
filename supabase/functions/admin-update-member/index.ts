import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";
const FIREBASE_PROJECT_ID="gen-lang-client-0921431379";
const FIREBASE_ISSUER=`https://securetoken.google.com/${FIREBASE_PROJECT_ID}`;
const FIREBASE_JWKS=createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const corsHeaders={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS","Content-Type":"application/json"};
function json(body:unknown,status=200){return new Response(JSON.stringify(body),{status,headers:corsHeaders});}
Deno.serve(async(req:Request)=>{
 if(req.method==="OPTIONS")return new Response("ok",{headers:corsHeaders});
 if(req.method!=="POST")return json({error:"Method not allowed"},405);
 try{
  const match=(req.headers.get("Authorization")??"").match(/^Bearer\s+(.+)$/i);
  if(!match)return json({error:"Firebase sign-in required"},401);
  const {payload}=await jwtVerify(match[1],FIREBASE_JWKS,{issuer:FIREBASE_ISSUER,audience:FIREBASE_PROJECT_ID});
  const callerUid=typeof payload.sub==="string"?payload.sub:"";
  if(!callerUid||callerUid.length>128)return json({error:"Invalid Firebase identity"},401);
  const body=await req.json().catch(()=>null);
  if(!body||typeof body!=="object"||Array.isArray(body))return json({error:"Invalid request body"},400);
  const targetUid=typeof body.targetUid==="string"?body.targetUid.trim():"";
  const status=typeof body.status==="string"?body.status.trim().toUpperCase():"";
  const tier=typeof body.tier==="string"?body.tier.trim().slice(0,40):"";
  const position=typeof body.position==="string"?body.position.trim().slice(0,100):"";
  const role=typeof body.role==="string"?body.role.trim().toUpperCase():"MEMBER";
  if(!targetUid||targetUid.length>128)return json({error:"Invalid target member"},400);
  if(!["PENDING","ACTIVE","HONORARY","SUSPENDED","REJECTED"].includes(status))return json({error:"Invalid membership status"},400);
  if(!tier)return json({error:"Membership tier is required"},400);
  if(!["ADMIN","MEMBER"].includes(role))return json({error:"Invalid member role"},400);
  const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!key)return json({error:"Server credentials are not configured"},500);
  const adminCheck=await fetch(`${url}/rest/v1/admins?user_id=eq.${encodeURIComponent(callerUid)}&select=user_id&limit=1`,{
   headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}
  });
  if(!adminCheck.ok)return json({error:"Administrator authorization could not be verified"},502);
  const admins=await adminCheck.json().catch(()=>[]);
  if(!Array.isArray(admins)||admins.length===0)return json({error:"Administrator access required"},403);
  const rpc=await fetch(`${url}/rest/v1/rpc/admin_update_empyr_member`,{
   method:"POST",headers:{apikey:key,Authorization:`Bearer ${key}`,"Content-Type":"application/json","Content-Profile":"public","Accept-Profile":"public"},
   body:JSON.stringify({p_target_uid:targetUid,p_status:status,p_tier:tier,p_position:position,p_role:role})
  });
  const result=await rpc.json().catch(()=>null);
  if(!rpc.ok||result?.ok!==true){console.error("Admin member update RPC failed",rpc.status);return json({error:"Member update could not be completed"},502);}
  return json({ok:true,role:result.role,membershipStatus:result.membership_status});
 }catch(error){console.error("Admin member update rejected",error instanceof Error?error.message:"unknown");return json({error:"Request could not be verified"},401);}
});