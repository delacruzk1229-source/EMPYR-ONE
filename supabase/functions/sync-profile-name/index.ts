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

function initialsFor(name: string): string {
  const parts = name.trim().split(/\s+/).filter(Boolean);
  if (parts.length === 1) return parts[0].slice(0, 2).toUpperCase();
  return (parts[0][0] + parts[parts.length - 1][0]).toUpperCase();
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  try {
    const authHeader = req.headers.get("Authorization") ?? "";
    const match = authHeader.match(/^Bearer\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);

    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, {
      issuer: FIREBASE_ISSUER,
      audience: FIREBASE_PROJECT_ID,
    });
    const uid = typeof payload.sub === "string" ? payload.sub : "";
    if (!uid || uid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    const screenName = typeof body?.screenName === "string" ? body.screenName.trim() : "";
    if (screenName.length < 2 || screenName.length > 100) {
      return json({ error: "Screen name must be between 2 and 100 characters" }, 400);
    }

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceKey) {
      return json({ error: "Supabase server credentials are not configured" }, 500);
    }

    const rpc = await fetch(`${supabaseUrl}/rest/v1/rpc/sync_empyr_profile_name`, {
      method: "POST",
      headers: {
        "apikey": serviceKey,
        "Authorization": `Bearer ${serviceKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        p_user_id: uid,
        p_screen_name: screenName,
        p_initials: initialsFor(screenName),
      }),
    });

    const result = await rpc.json().catch(() => null);
    if (!rpc.ok) {
      console.error("Profile sync RPC failed", rpc.status);
      return json({ error: "Supabase profile synchronization failed" }, 502);
    }
    if (result?.ok !== true) {
      return json({ error: "This member profile has not been migrated to Supabase yet", code: "PROFILE_NOT_MIGRATED" }, 409);
    }
    return json({ ok: true, updated: result.updated ?? {} });
  } catch (error) {
    console.error("Profile sync request rejected", error instanceof Error ? error.message : "Unknown error");
    return json({ error: "Profile synchronization request could not be verified" }, 401);
  }
});
