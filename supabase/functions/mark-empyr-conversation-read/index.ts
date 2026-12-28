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
    const { payload: jwt } = await jwtVerify(match[1], JWKS, { issuer: ISS, audience: PID });
    const uid = typeof jwt.sub === "string" ? jwt.sub : "";
    if (!uid || uid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    const conversationId = typeof body?.conversationId === "string" ? body.conversationId.trim() : "";
    if (!/^[A-Za-z0-9_-]{1,128}$/.test(conversationId)) {
      return json({ error: "Invalid conversation ID" }, 400);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !key) return json({ error: "Server credentials are not configured" }, 500);

    const profileUrl = new URL(`${url}/rest/v1/member_profiles`);
    profileUrl.searchParams.set("user_id", `eq.${uid}`);
    profileUrl.searchParams.set("select", "membership_status,role");
    const profileResponse = await fetch(profileUrl, {
      headers: { apikey: key, Authorization: `Bearer ${key}`, "Accept-Profile": "empyr_app" },
    });
    const profiles = profileResponse.ok ? await profileResponse.json().catch(() => []) : [];
    const profile = Array.isArray(profiles) ? profiles[0] : null;
    if (!profile || !(["ACTIVE", "HONORARY"].includes(profile.membership_status) || profile.role === "ADMIN")) {
      return json({ error: "Approved membership is required" }, 403);
    }

    const conversationUrl = new URL(`${url}/rest/v1/conversations`);
    conversationUrl.searchParams.set("id", `eq.${conversationId}`);
    conversationUrl.searchParams.set("select", "id,payload");
    const conversationResponse = await fetch(conversationUrl, {
      headers: { apikey: key, Authorization: `Bearer ${key}`, "Accept-Profile": "empyr_app" },
    });
    const rows = conversationResponse.ok ? await conversationResponse.json().catch(() => []) : [];
    const row = Array.isArray(rows) ? rows[0] : null;
    if (!row) return json({ error: "Conversation not found" }, 404);

    const currentPayload = row.payload && typeof row.payload === "object" ? row.payload : {};
    const participants = Array.isArray(currentPayload.participantUids)
      ? currentPayload.participantUids.filter((value: unknown): value is string => typeof value === "string")
      : [];
    if (!participants.includes(uid)) return json({ error: "You are not a member of this conversation" }, 403);

    const readAtByUid = currentPayload.readAtByUid && typeof currentPayload.readAtByUid === "object"
      ? currentPayload.readAtByUid
      : {};
    const unreadCounts = currentPayload.unreadCounts && typeof currentPayload.unreadCounts === "object"
      ? currentPayload.unreadCounts
      : {};
    const now = new Date().toISOString();
    const nextPayload = {
      ...currentPayload,
      readAtByUid: { ...readAtByUid, [uid]: now },
      unreadCounts: { ...unreadCounts, [uid]: 0 },
    };

    const updateConversationUrl = new URL(`${url}/rest/v1/conversations`);
    updateConversationUrl.searchParams.set("id", `eq.${conversationId}`);
    const updateResponse = await fetch(updateConversationUrl, {
      method: "PATCH",
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        "Content-Type": "application/json",
        "Content-Profile": "empyr_app",
        "Prefer": "return=minimal",
      },
      body: JSON.stringify({ payload: nextPayload, updated_at: now }),
    });
    if (!updateResponse.ok) {
      console.error("Conversation read state update failed", updateResponse.status);
      return json({ error: "Read status could not be saved" }, 502);
    }

    const participantUrl = new URL(`${url}/rest/v1/conversation_participants`);
    participantUrl.searchParams.set("conversation_id", `eq.${conversationId}`);
    participantUrl.searchParams.set("user_id", `eq.${uid}`);
    const participantResponse = await fetch(participantUrl, {
      method: "PATCH",
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        "Content-Type": "application/json",
        "Content-Profile": "empyr_app",
        "Prefer": "return=minimal",
      },
      body: JSON.stringify({ unread_count: 0 }),
    });
    if (!participantResponse.ok) {
      console.error("Conversation participant unread reset failed", participantResponse.status);
    }

    return json({ ok: true, conversationId, readAt: now });
  } catch (error) {
    console.error("Conversation read request rejected", error instanceof Error ? error.message : "unknown");
    return json({ error: "Request could not be verified" }, 401);
  }
});
