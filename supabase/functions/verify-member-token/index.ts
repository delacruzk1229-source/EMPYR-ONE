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
  await jwtVerify(m[1],JWKS,{issuer:ISS,audience:PID});
  const body=await req.json().catch(()=>null);const token=typeof body?.token==="string"?body.token.trim().replace(/^empyrconnect:\/\/verify\//,""):"";
  if(!token||token.length>128)return json({error:"Invalid verification token"},400);
  const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!key)return json({error:"Server credentials are not configured"},500);
  const r=await fetch(`${url}/rest/v1/verification_tokens?token=eq.${encodeURIComponent(token)}&select=token,user_id,membership_status,valid,payload,created_at,updated_at&limit=1`,{headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}});
  if(!r.ok)return json({error:"Verification lookup failed"},502);
  const rows=await r.json();const row=Array.isArray(rows)?rows[0]:null;if(!row)return json({ok:true,record:null});
  const p=row.payload??{};
  return json({ok:true,record:{id:row.token,token:row.token,userId:row.user_id,empyrScreenName:p.empyrScreenName??"",memberId:p.memberId??"",
   membershipStatus:row.membership_status,starshipName:p.starshipName??"EMPYR INTERNATIONAL",position:p.position??"Member",
   avatarInitials:p.avatarInitials??"EM",valid:row.valid===true,createdAt:row.created_at,updatedAt:row.updated_at}});
 }catch(e){console.error("Verification lookup rejected",e instanceof Error?e.message:"unknown");return json({error:"Verification request could not be verified"},401);}
});