import { createRemoteJWKSet, jwtVerify } from "npm:jose@5.9.6";

const FIREBASE_PROJECT_ID = "gen-lang-client-0921431379";
const FIREBASE_ISSUER = `https://securetoken.google.com/${FIREBASE_PROJECT_ID}`;
const FIREBASE_JWKS = createRemoteJWKSet(new URL("https://www.googleapis.com/service_accounts/v1/jwk/securetoken@system.gserviceaccount.com"));
const BOOTSTRAPPED_ADMIN_EMAIL = "darylaxl28@gmail.com";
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
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);
    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, { issuer: FIREBASE_ISSUER, audience: FIREBASE_PROJECT_ID });
    const uid = typeof payload.sub === "string" ? payload.sub : "";
    if (!uid || uid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);
    const email = typeof payload.email === "string" ? payload.email.trim().toLowerCase() : "";
    const emailVerified = payload.email_verified === true;
    const body = await req.json().catch(() => ({}));
    if (!body || typeof body !== "object" || Array.isArray(body)) return json({ error: "Invalid request body" }, 400);
    const displayName = typeof body.displayName === "string" ? body.displayName.trim().slice(0, 100) : "";
    const isBootstrappedAdmin = emailVerified && email === BOOTSTRAPPED_ADMIN_EMAIL;
    const token = `tok_${uid.replace(/[^a-zA-Z0-9]/g, "").slice(0, 10)}_${crypto.randomUUID().replace(/-/g, "").slice(0, 8)}`;
    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceKey) return json({ error: "Server credentials are not configured" }, 500);
    const rpc = await fetch(`${supabaseUrl}/rest/v1/rpc/bootstrap_empyr_member_profile`, {
      method: "POST",
      headers: { apikey: serviceKey, Authorization: `Bearer ${serviceKey}`, "Content-Type": "application/json" },
      body: JSON.stringify({ p_user_id: uid, p_email: email || null, p_display_name: displayName || null,
        p_is_bootstrapped_admin: isBootstrappedAdmin, p_verification_token: token }),
    });
    const result = await rpc.json().catch(() => null);
    if (!rpc.ok || result?.ok !== true) {
      console.error("Profile bootstrap RPC failed", rpc.status);
      return json({ error: "Member profile could not be initialized" }, 502);
    }
    return json({ ok: true, created: result.created === true, role: result.role ?? null });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unknown error";
    console.error("Profile bootstrap request rejected", message);
    return json({ error: "Profile bootstrap request could not be verified" }, 401);
  }
});