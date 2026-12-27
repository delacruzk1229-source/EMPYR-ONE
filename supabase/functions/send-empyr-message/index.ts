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
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);
    const { payload } = await jwtVerify(match[1], JWKS, { issuer: ISS, audience: PID });
    const senderUid = typeof payload.sub === "string" ? payload.sub : "";
    if (!senderUid || senderUid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    const messageId = typeof body?.messageId === "string" ? body.messageId.trim() : "";
    const conversationId = typeof body?.conversationId === "string" ? body.conversationId.trim() : "";
    const senderScreenName = typeof body?.senderScreenName === "string" ? body.senderScreenName.trim().slice(0, 100) : "";
    const messageBody = typeof body?.body === "string" ? body.body.trim() : "";
    const messagePayload = body?.messagePayload && typeof body.messagePayload === "object" &&
      !Array.isArray(body.messagePayload) ? body.messagePayload : {};
    if (!/^msg_[A-Za-z0-9_-]{1,80}$/.test(messageId) || !conversationId ||
        conversationId.length > 128 || !messageBody || messageBody.length > 2000) {
      return json({ error: "Invalid message details" }, 400);
    }
    if (JSON.stringify(messagePayload).length > 1500000) {
      return json({ error: "Message attachment payload is too large" }, 413);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !key) return json({ error: "Server credentials are not configured" }, 500);
    const rpc = await fetch(`${url}/rest/v1/rpc/send_empyr_message`, {
      method: "POST",
      headers: {
        apikey: key,
        Authorization: `Bearer ${key}`,
        "Content-Type": "application/json",
        "Content-Profile": "public",
        "Accept-Profile": "public",
      },
      body: JSON.stringify({
        p_sender_uid: senderUid,
        p_message_id: messageId,
        p_conversation_id: conversationId,
        p_sender_screen_name: senderScreenName,
        p_body: messageBody,
        p_message_payload: messagePayload,
      }),
    });
    const result = await rpc.json().catch(() => null);
    if (!rpc.ok || !result?.messageId) {
      console.error("Atomic message send failed", rpc.status);
      return json({ error: "Message could not be sent" }, 502);
    }
    return json({ ok: true, messageId: result.messageId, conversationId: result.conversationId });
  } catch (error) {
    console.error("Message request rejected", error instanceof Error ? error.message : "unknown");
    return json({ error: "Request could not be verified" }, 401);
  }
});
