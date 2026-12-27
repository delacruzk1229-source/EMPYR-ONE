import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";

const PID = "gen-lang-client-0921431379";
const ISS = `https://securetoken.google.com/${PID}`;
const JWKS = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: CORS });

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  try {
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);
    const { payload } = await jwtVerify(match[1], JWKS, { issuer: ISS, audience: PID });
    const creatorUid = typeof payload.sub === "string" ? payload.sub : "";
    if (!creatorUid || creatorUid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    const conversationId = typeof body?.conversationId === "string" ? body.conversationId.trim() : "";
    const groupName = typeof body?.groupName === "string" ? body.groupName.trim() : "";
    const groupPhotoData = body?.groupPhotoData == null ? null : body.groupPhotoData;
    const memberUids = Array.isArray(body?.memberUids)
      ? body.memberUids.filter((v: unknown): v is string => typeof v === "string").map((v: string) => v.trim())
      : [];
    if (!/^grp_[A-Za-z0-9_-]{1,80}$/.test(conversationId) || groupName.length < 1 || groupName.length > 60 ||
        memberUids.length < 2 || memberUids.length > 50 || new Set(memberUids).size !== memberUids.length ||
        memberUids.some((uid: string) => !uid || uid.length > 128) || !memberUids.includes(creatorUid)) {
      return json({ error: "Invalid group conversation details" }, 400);
    }
    if (groupPhotoData !== null && (typeof groupPhotoData !== "string" || groupPhotoData.length > 600000)) {
      return json({ error: "Group photo is invalid or too large" }, 400);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !key) return json({ error: "Server credentials are not configured" }, 500);
    const rpc = await fetch(`${url}/rest/v1/rpc/create_empyr_group_conversation`, {
      method: "POST",
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        "Content-Type": "application/json",
        "Content-Profile": "public",
        "Accept-Profile": "public",
      },
      body: JSON.stringify({
        p_creator_uid: creatorUid,
        p_conversation_id: conversationId,
        p_group_name: groupName,
        p_group_photo_data: groupPhotoData,
        p_member_uids: memberUids,
      }),
    });
    const result = await rpc.json().catch(() => null);
    if (!rpc.ok || result?.ok !== true) {
      console.error("Group conversation creation failed", rpc.status);
      return json({ error: "Group conversation could not be created" }, 502);
    }
    return json({ ok: true, conversationId });
  } catch (error) {
    console.error("Group conversation request rejected", error instanceof Error ? error.message : "unknown");
    return json({ error: "Request could not be verified" }, 401);
  }
});
