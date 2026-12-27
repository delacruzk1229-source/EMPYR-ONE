import "jsr:@supabase/functions-js/edge-runtime.d.ts";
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
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: corsHeaders });

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: corsHeaders });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);

  try {
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\s+(.+)$/i);
    if (!match) return json({ error: "Firebase sign-in required" }, 401);

    const { payload } = await jwtVerify(match[1], FIREBASE_JWKS, {
      issuer: FIREBASE_ISSUER,
      audience: FIREBASE_PROJECT_ID,
    });
    const uid = typeof payload.sub === "string" ? payload.sub : "";
    if (!uid || uid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceKey) return json({ error: "Storage service is not configured" }, 500);

    const adminResponse = await fetch(
      `${supabaseUrl}/rest/v1/admins?user_id=eq.${encodeURIComponent(uid)}&select=user_id&limit=1`,
      {
        headers: {
          apikey: serviceKey,
          Authorization: `Bearer ${serviceKey}`,
          "Accept-Profile": "empyr_app",
        },
      },
    );
    if (!adminResponse.ok) {
      console.error("Supabase admin lookup failed", adminResponse.status);
      return json({ error: "Unable to verify EMPYR administrator access" }, 502);
    }
    const admins = await adminResponse.json().catch(() => null);
    if (!Array.isArray(admins) || !admins.some((row) => row?.user_id === uid)) {
      return json({ error: "EMPYR administrator access is required" }, 403);
    }

    const body = await req.json().catch(() => null);
    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return json({ error: "Upload details are required" }, 400);
    }
    const fileName = typeof body.fileName === "string" ? body.fileName : "";
    const contentType = typeof body.contentType === "string" ? body.contentType : "";
    const allowed = new Set(["image/jpeg", "image/png", "image/webp"]);
    if (!allowed.has(contentType)) return json({ error: "Only JPG, PNG, and WEBP event photos are allowed" }, 400);
    if (!fileName || fileName.length > 180) return json({ error: "Invalid image filename" }, 400);

    const extension = contentType === "image/jpeg" ? "jpg" : contentType === "image/png" ? "png" : "webp";
    const safeName = fileName.replace(/[^a-zA-Z0-9._-]/g, "_").slice(0, 100);
    const objectPath = `${uid}/${crypto.randomUUID()}-${safeName.replace(/\.[^.]+$/, "")}.${extension}`;
    const encodedPath = objectPath.split("/").map(encodeURIComponent).join("/");
    const signResponse = await fetch(
      `${supabaseUrl}/storage/v1/object/upload/sign/event-photos/${encodedPath}`,
      {
        method: "POST",
        headers: {
          apikey: serviceKey,
          Authorization: `Bearer ${serviceKey}`,
          "Content-Type": "application/json",
        },
        body: JSON.stringify({}),
      },
    );
    const signed = await signResponse.json().catch(() => null);
    if (!signResponse.ok || typeof signed?.token !== "string") {
      console.error("Supabase signed upload URL creation failed", signResponse.status);
      return json({ error: "Could not prepare the event photo upload" }, 502);
    }

    return json({
      ok: true,
      path: objectPath,
      uploadUrl: `${supabaseUrl}/storage/v1/object/upload/sign/event-photos/${encodedPath}?token=${encodeURIComponent(signed.token)}`,
      publicUrl: `${supabaseUrl}/storage/v1/object/public/event-photos/${encodedPath}`,
      contentType,
    });
  } catch (error) {
    console.error("Event photo upload authorization failed", error instanceof Error ? error.message : "unknown");
    return json({ error: "Your EMPYR account could not be verified" }, 401);
  }
});
