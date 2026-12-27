import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";

const FIREBASE_PROJECT_ID = "gen-lang-client-0921431379";
const FIREBASE_ISSUER = `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`;
const FIREBASE_JWKS = createRemoteJWKSet(
  new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"),
);

const corsHeaders = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};

function json(body: unknown, status = 200) {
  return new Response(JSON.stringify(body), { status, headers: corsHeaders });
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  try {
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);

    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, {
      issuer: FIREBASE_ISSUER,
      audience: FIREBASE_PROJECT_ID,
    });
    const uid = typeof payload.sub === "string" ? payload.sub : "";
    if (!uid || uid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return json({ error: "A review request is required" }, 400);
    }
    const requestId = typeof body.requestId === "string" ? body.requestId.trim() : "";
    const reviewerName = typeof body.reviewerName === "string" ? body.reviewerName.trim().slice(0, 100) : "";
    if (!requestId || requestId.length > 128 || typeof body.approve !== "boolean" || !reviewerName) {
      return json({ error: "Review request details are invalid" }, 400);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceKey) return json({ error: "Server credentials are not configured" }, 500);

    const headers = {
      "apikey": serviceKey,
      "Authorization": `Bearer ${serviceKey}`,
      "Accept-Profile": "empyr_app",
      "Content-Profile": "empyr_app",
    };
    const adminResponse = await fetch(
      `${supabaseUrl}/rest/v1/admins?select=user_id&user_id=eq.${encodeURIComponent(uid)}&limit=1`,
      { headers },
    );
    if (!adminResponse.ok) {
      console.error("Admin verification query failed", adminResponse.status);
      return json({ error: "Administrator verification failed" }, 502);
    }
    const admins = await adminResponse.json().catch(() => []);
    if (!Array.isArray(admins) || admins.length === 0) {
      return json({ error: "Firebase administrator access required" }, 403);
    }

    const rpcResponse = await fetch(
      `${supabaseUrl}/rest/v1/rpc/review_empyr_name_change_request`,
      {
        method: "POST",
        headers: {
          ...headers,
          "Accept-Profile": "public",
          "Content-Profile": "public",
          "Content-Type": "application/json",
        },
        body: JSON.stringify({
          p_request_id: requestId,
          p_approve: body.approve,
          p_reviewer_uid: uid,
          p_reviewer_name: reviewerName,
        }),
      },
    );
    const result = await rpcResponse.json().catch(() => null);
    if (!rpcResponse.ok) {
      console.error("Name change review RPC failed", rpcResponse.status, result?.code ?? "");
      return json({ error: result?.message ?? "Name change review failed" }, 400);
    }
    if (!result || result.ok !== true) return json({ error: "Name change review was not confirmed" }, 502);
    return json(result);
  } catch (error) {
    console.error("Name change review request rejected", error instanceof Error ? error.message : "Unknown error");
    return json({ error: "The review request could not be verified" }, 401);
  }
});
