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
    const participantUids = Array.isArray(body?.participantUids)
      ? body.participantUids.filter((v: unknown): v is string => typeof v === "string").map((v: string) => v.trim())
      : [];
    if (!/^conv_[A-Za-z0-9_-]{1,120}$/.test(conversationId) ||
        participantUids.length !== 2 || new Set(participantUids).size !== 2 ||
        participantUids.some((uid: string) => !uid || uid.length > 128) ||
        !participantUids.includes(creatorUid)) {
      return json({ error: "Invalid direct conversation details" }, 400);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !key) return json({ error: "Server credentials are not configured" }, 500);
    const rpc = await fetch(`${url}/rest/v1/rpc/ensure_empyr_direct_conversation`, {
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
        p_participant_uids: participantUids,
      }),
    });
    const result = await rpc.json().catch(() => null);
    if (!rpc.ok || result?.ok !== true) {
      console.error("Direct conversation setup failed", rpc.status);
      return json({ error: "Direct conversation could not be created" }, 502);
    }
    return json({ ok: true, conversationId });
  } catch (error) {
    console.error("Direct conversation request rejected", error instanceof Error ? error.message : "unknown");
    return json({ error: "Request could not be verified" }, 401);
  }
});
