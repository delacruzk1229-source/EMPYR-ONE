import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";
const PID="gen-lang-client-0921431379",ISS=`https://securetoken.google.com/${PID}`;
const JWKS=createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const C={"Access-Control-Allow-Origin":"*","Access-Control-Allow-Headers":"authorization, apikey, content-type","Access-Control-Allow-Methods":"POST, OPTIONS","Content-Type":"application/json"};
const json=(b:unknown,s=200)=>new Response(JSON.stringify(b),{status:s,headers:C});
Deno.serve(async(req:Request)=>{
 if(req.method==="OPTIONS")return new Response("ok",{headers:C});
 if(req.method!=="POST")return json({error:"Method not allowed"},405);
 try{
  const m=(req.headers.get("Authorization")??"").match(/^Bearer\s+(.+)$/i);if(!m)return json({error:"Firebase sign-in required"},401);
  const {payload}=await jwtVerify(m[1],JWKS,{issuer:ISS,audience:PID});
  const actor=typeof payload.sub==="string"?payload.sub:"";if(!actor)return json({error:"Invalid Firebase identity"},401);
  const body=await req.json().catch(()=>null);
  const conversationId=typeof body?.conversationId==="string"?body.conversationId.trim():"";
  const action=typeof body?.action==="string"?body.action.trim().toUpperCase():"";
  const targetUids=Array.isArray(body?.targetUids)?body.targetUids.filter((x:unknown):x is string=>typeof x==="string").map((x:string)=>x.trim()):[];
  if(!conversationId||conversationId.length>128||!["ADD","REMOVE"].includes(action)||targetUids.length<1||targetUids.length>50)
   return json({error:"Invalid group membership request"},400);
  if(new Set(targetUids).size!==targetUids.length)return json({error:"Duplicate group members were selected"},400);
  const url=Deno.env.get("SUPABASE_URL"),key=Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
  if(!url||!key)return json({error:"Server credentials are not configured"},500);
  const conversationUrl=new URL(`${url}/rest/v1/conversations`);
  conversationUrl.searchParams.set("id",`eq.${conversationId}`);
  conversationUrl.searchParams.set("select","id,is_group,created_by_uid,payload");
  const conversationResponse=await fetch(conversationUrl,{
   headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}
  });
  const conversations=conversationResponse.ok?await conversationResponse.json().catch(()=>[]):[];
  const conversation=Array.isArray(conversations)?conversations[0]:null;
  if(!conversation)return json({error:"Conversation not found"},404);
  const conversationPayload=conversation.payload&&typeof conversation.payload==="object"?conversation.payload:{};
  const hasGroupName=typeof conversationPayload.groupName==="string"&&conversationPayload.groupName.trim().length>0;
  if(conversation.is_group!==true&&!conversationId.startsWith("grp_")&&!hasGroupName)
   return json({error:"Members can only be changed in group conversations"},400);

  // Membership management is restricted to the group creator or an EMPYR administrator.
  // The actor identity comes only from the verified Firebase token, never from request JSON.
  const isCreator=conversation.created_by_uid===actor;
  const [adminResponse,profileResponse]=await Promise.all([
   fetch(`${url}/rest/v1/admins?user_id=eq.${encodeURIComponent(actor)}&select=user_id&limit=1`,{
    headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}
   }),
   fetch(`${url}/rest/v1/member_profiles?user_id=eq.${encodeURIComponent(actor)}&select=membership_status,role,tier,payload&limit=1`,{
    headers:{apikey:key,Authorization:`Bearer ${key}`,"Accept-Profile":"empyr_app"}
   })
  ]);
  if(!adminResponse.ok||!profileResponse.ok)
   return json({error:"Group permissions could not be verified"},502);
  const adminRows=await adminResponse.json().catch(()=>[]);
  const profileRows=await profileResponse.json().catch(()=>[]);
  const profile=Array.isArray(profileRows)?profileRows[0]:null;
  const profilePayload=profile?.payload&&typeof profile.payload==="object"?profile.payload:{};
  const role=String(profile?.role||"").trim().toUpperCase();
  const status=String(profile?.membership_status||"").trim().toUpperCase();
  const tier=String(profile?.tier||profilePayload.tier||"").trim().toUpperCase();
  const position=String(profilePayload.position||"").trim().toUpperCase();
  const leadership=new Set(["FOUNDER","CO-FOUNDER","COMMANDER"]);
  const isGlobalAdmin=Array.isArray(adminRows)&&adminRows.some((row:unknown)=>
   typeof row==="object"&&row!==null&&(row as {user_id?:unknown}).user_id===actor
  );
  const isProfileAdmin=role==="ADMIN";
  const isApprovedMember=isGlobalAdmin||isProfileAdmin||status==="ACTIVE"||status==="HONORARY";
  if(!isApprovedMember)
   return json({error:"An approved EMPYR member account is required"},403);
  const isAdmin=isGlobalAdmin||isProfileAdmin||leadership.has(tier)||leadership.has(position);
  if(!isCreator&&!isAdmin)
   return json({error:"Only the group creator or an authorized admin may manage members"},403);

  const rpc=await fetch(`${url}/rest/v1/rpc/manage_empyr_group_members`,{
   method:"POST",headers:{apikey:key,Authorization:`Bearer ${key}`,"Content-Type":"application/json","Content-Profile":"public","Accept-Profile":"public"},
   body:JSON.stringify({p_conversation_id:conversationId,p_actor_uid:actor,p_action:action,p_target_uids:targetUids})
  });
  const result=await rpc.json().catch(()=>null);
  if(!rpc.ok||result?.ok!==true){
   const message=typeof result?.message==="string"?result.message:"Group membership could not be updated";
   return json({error:message},rpc.status===400?400:502);
  }
  return json({ok:true,changed:result.changed??0});
 }catch(e){console.error("Group membership update rejected",e instanceof Error?e.message:"unknown");return json({error:"Request could not be verified"},401);}
});