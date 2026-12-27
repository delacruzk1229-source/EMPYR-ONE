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

function cleanString(value: unknown, max: number, field: string, min = 0): string | undefined {
  if (value === undefined) return undefined;
  if (typeof value !== "string") throw new Error(`${field} must be text`);
  const clean = value.trim();
  if (clean.length < min || clean.length > max) throw new Error(`${field} must be ${min}-${max} characters`);
  return clean;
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
    if (!body || typeof body !== "object" || Array.isArray(body)) {
      return json({ error: "A profile object is required" }, 400);
    }

    const profile: Record<string, unknown> = {};
    const displayName = cleanString(body.displayName, 100, "Display name", 2);
    const screenName = cleanString(body.empyrScreenName ?? body.screenName, 100, "EMPYR Screen Name", 2);
    const fullName = cleanString(body.fullName, 100, "Full name", 0);
    const username = cleanString(body.username, 40, "Username", 3);
    const bio = cleanString(body.bio, 500, "Bio", 0);
    const phone = cleanString(body.phone, 40, "Phone", 0);
    const position = cleanString(body.position, 100, "Position", 0);
    const photoData = body.photoData;
    const country = cleanString(body.country, 80, "Country", 0);
    const timeZoneId = cleanString(body.timeZoneId, 64, "Time zone", 1);
    const themeMode = cleanString(body.themeMode, 5, "Theme", 4);
    if (displayName !== undefined) profile.displayName = displayName;
    if (screenName !== undefined) profile.empyrScreenName = screenName;
    if (fullName !== undefined) profile.fullName = fullName;
    if (username !== undefined) profile.username = username;
    if (bio !== undefined) profile.bio = bio;
    if (phone !== undefined) profile.phone = phone;
    if (position !== undefined) profile.position = position;
    if (country !== undefined) profile.country = country;
    if (timeZoneId !== undefined) profile.timeZoneId = timeZoneId;
    if (themeMode !== undefined) {
      if (!["DARK", "LIGHT"].includes(themeMode)) return json({ error: "Theme must be DARK or LIGHT" }, 400);
      profile.themeMode = themeMode;
    }
    if (photoData !== undefined) {
      if (photoData !== null && (typeof photoData !== "string" || photoData.length > 600000)) {
        return json({ error: "Profile photo is invalid or too large" }, 400);
      }
      profile.photoData = photoData;
    }

    const birthdayMonth = body.birthdayMonth;
    const birthdayDay = body.birthdayDay;
    const birthdayYear = body.birthdayYear;
    const hideBirthday = body.hideBirthday;
    if (birthdayMonth !== undefined || birthdayDay !== undefined) {
      const validMonth = Number.isInteger(birthdayMonth) && birthdayMonth >= 1 && birthdayMonth <= 12;
      const maxDay = validMonth ? new Date(Date.UTC(2000, birthdayMonth, 0)).getUTCDate() : 0;
      if (!validMonth || !Number.isInteger(birthdayDay) || birthdayDay < 1 || birthdayDay > maxDay) {
        return json({ error: "Birthday month or day is invalid" }, 400);
      }
      profile.birthdayMonth = birthdayMonth;
      profile.birthdayDay = birthdayDay;
    }
    if (birthdayYear !== undefined) {
      const currentYear = new Date().getUTCFullYear();
      if (!Number.isInteger(birthdayYear) || birthdayYear < 1900 || birthdayYear > currentYear) {
        return json({ error: "Birthday year is invalid" }, 400);
      }
      profile.birthdayYear = birthdayYear;
    }
    if (hideBirthday !== undefined) {
      if (typeof hideBirthday !== "boolean") return json({ error: "Birthday visibility must be boolean" }, 400);
      profile.hideBirthday = hideBirthday;
    }

    const effectiveName = (profile.empyrScreenName ?? profile.displayName) as string | undefined;
    if (effectiveName) {
      profile.displayName = effectiveName;
      profile.empyrScreenName = effectiveName;
      profile.avatarInitials = initialsFor(effectiveName);
    }
    if (Object.keys(profile).length === 0) return json({ error: "No editable profile fields were supplied" }, 400);

    const supabaseUrl = Deno.env.get("SUPABASE_URL");
    const serviceKey = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!supabaseUrl || !serviceKey) {
      return json({ error: "Supabase server credentials are not configured" }, 500);
    }

    const rpc = await fetch(`${supabaseUrl}/rest/v1/rpc/sync_empyr_profile`, {
      method: "POST",
      headers: {
        "apikey": serviceKey,
        "Authorization": `Bearer ${serviceKey}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({ p_user_id: uid, p_profile: profile }),
    });

    const result = await rpc.json().catch(() => null);
    if (!rpc.ok) {
      console.error("Full profile sync RPC failed", rpc.status);
      return json({ error: "Supabase profile synchronization failed" }, 502);
    }
    if (result?.ok !== true) {
      return json({ error: "This member profile has not been migrated to Supabase yet", code: "PROFILE_NOT_MIGRATED" }, 409);
    }
    return json({ ok: true, updated: result.updated ?? {} });
  } catch (error) {
    const message = error instanceof Error ? error.message : "Unknown error";
    if (/must be|characters/.test(message)) return json({ error: message }, 400);
    console.error("Profile sync request rejected", message);
    return json({ error: "Profile synchronization request could not be verified" }, 401);
  }
});
