import { importPKCS8, SignJWT } from "npm:jose@5.9.6";

const SUPABASE_URL = Deno.env.get("SUPABASE_URL") ?? "";
const SERVICE_ROLE_KEY = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY") ?? "";
const CORS = {
  "Access-Control-Allow-Origin": "*",
  "Access-Control-Allow-Headers": "authorization, apikey, content-type",
  "Access-Control-Allow-Methods": "POST, OPTIONS",
  "Content-Type": "application/json",
};
const json = (body: unknown, status = 200) =>
  new Response(JSON.stringify(body), { status, headers: CORS });

let cachedGoogleToken = "";
let cachedGoogleTokenExpiresAt = 0;

async function supabaseRpc(name: string, args: Record<string, unknown>): Promise<unknown> {
  const response = await fetch(`${SUPABASE_URL}/rest/v1/rpc/${name}`, {
    method: "POST",
    headers: {
      apikey: SERVICE_ROLE_KEY,
      Authorization: `Bearer ${SERVICE_ROLE_KEY}`,
      "Content-Type": "application/json",
      "Content-Profile": "public",
      "Accept-Profile": "public",
    },
    body: JSON.stringify(args),
  });
  const text = await response.text();
  if (!response.ok) throw new Error(`Supabase RPC ${name} failed (HTTP ${response.status})`);
  return text ? JSON.parse(text) : null;
}

async function completeRpc(name: string, args: Record<string, unknown>): Promise<void> {
  const result = await supabaseRpc(name, args);
  if (!result || typeof result !== "object" || (result as { ok?: unknown }).ok !== true) {
    throw new Error(`Supabase RPC ${name} did not acknowledge the completion`);
  }
}

async function getGoogleAccessToken(serviceAccount: Record<string, string>): Promise<string> {
  const now = Math.floor(Date.now() / 1000);
  if (cachedGoogleToken && cachedGoogleTokenExpiresAt > now + 60) return cachedGoogleToken;
  if (!serviceAccount.client_email || !serviceAccount.private_key || !serviceAccount.project_id) {
    throw new Error("FCM service-account secret is incomplete");
  }
  const privateKey = await importPKCS8(serviceAccount.private_key, "RS256");
  const assertion = await new SignJWT({
    scope: "https://www.googleapis.com/auth/firebase.messaging",
  })
    .setProtectedHeader({ alg: "RS256", typ: "JWT" })
    .setIssuer(serviceAccount.client_email)
    .setSubject(serviceAccount.client_email)
    .setAudience("https://oauth2.googleapis.com/token")
    .setIssuedAt(now)
    .setExpirationTime(now + 3600)
    .sign(privateKey);

  const response = await fetch("https://oauth2.googleapis.com/token", {
    method: "POST",
    headers: { "Content-Type": "application/x-www-form-urlencoded" },
    body: new URLSearchParams({
      grant_type: "urn:ietf:params:oauth:grant-type:jwt-bearer",
      assertion,
    }),
  });
  const result = await response.json().catch(() => null);
  if (!response.ok || typeof result?.access_token !== "string") {
    throw new Error("Google OAuth token exchange failed");
  }
  cachedGoogleToken = result.access_token;
  cachedGoogleTokenExpiresAt = now + Number(result.expires_in || 3600);
  return cachedGoogleToken;
}

async function fetchUserTokens(userId: string): Promise<Array<{ id: string; token: string }>> {
  const query = new URLSearchParams({ user_id: `eq.${userId}`, select: "id,token" });
  const response = await fetch(`${SUPABASE_URL}/rest/v1/user_fcm_tokens?${query.toString()}`, {
    headers: {
      apikey: SERVICE_ROLE_KEY,
      Authorization: `Bearer ${SERVICE_ROLE_KEY}`,
      "Accept-Profile": "empyr_app",
    },
  });
  if (!response.ok) throw new Error(`FCM token lookup failed (HTTP ${response.status})`);
  return (await response.json()).filter((row: unknown) =>
    row && typeof row === "object" &&
    typeof (row as { id?: unknown }).id === "string" &&
    typeof (row as { token?: unknown }).token === "string"
  ) as Array<{ id: string; token: string }>;
}

async function fetchSourceRow(table: string, id: string, select: string): Promise<Record<string, unknown> | null> {
  const allowed = new Set(["chat_messages", "community_post_comments", "birthday_greetings", "user_notifications"]);
  if (!allowed.has(table) || !id) return null;
  const query = new URLSearchParams({ id: `eq.${id}`, select, limit: "1" });
  const response = await fetch(`${SUPABASE_URL}/rest/v1/${table}?${query.toString()}`, {
    headers: {
      apikey: SERVICE_ROLE_KEY,
      Authorization: `Bearer ${SERVICE_ROLE_KEY}`,
      "Accept-Profile": "empyr_app",
    },
  });
  if (!response.ok) throw new Error(`Push navigation lookup failed for ${table} (HTTP ${response.status})`);
  const rows = await response.json();
  return Array.isArray(rows) && rows.length > 0 ? rows[0] as Record<string, unknown> : null;
}

async function resolveNavigation(item: Record<string, unknown>): Promise<{ route: string; target_id: string } | null> {
  const type = String(item.notification_type || "").trim().toLowerCase();
  const table = String(item.source_table || "").trim();
  const sourceId = String(item.source_id || "").trim();

  // User-notification rows carry their own destination. Normalize chat routes to
  // the deep-link route accepted by MainActivity, including legacy chat/<id> values.
  if (table === "user_notifications") {
    const row = await fetchSourceRow(table, sourceId, "payload");
    const payload = row?.payload && typeof row.payload === "object"
      ? row.payload as Record<string, unknown>
      : {};
    const rawRoute = String(payload.targetRoute || "").trim().replace(/^\/+|\/+$/g, "");
    const payloadTarget = String(payload.targetId || "").trim();
    const routeParts = rawRoute.split("/", 2);
    const routeName = String(routeParts[0] || "").toLowerCase();
    const routeTarget = String(routeParts[1] || "").split("?")[0];
    const targetId = payloadTarget || routeTarget;
    if ((routeName === "chat" || routeName === "message") && targetId) {
      return { route: "message", target_id: targetId };
    }
    if ((routeName === "feed_post" || routeName === "post") && targetId) {
      return { route: "feed_post", target_id: targetId };
    }
    if ((routeName === "announcements" || routeName === "announcement") && targetId) {
      return { route: "announcements", target_id: targetId };
    }
    return null;
  }

  if (type === "message" && table === "chat_messages") {
    const row = await fetchSourceRow(table, sourceId, "conversation_id");
    const conversationId = String(row?.conversation_id || "");
    return conversationId ? { route: "message", target_id: conversationId } : null;
  }
  if (type === "feed_comment" && table === "community_post_comments") {
    const row = await fetchSourceRow(table, sourceId, "post_id");
    const postId = String(row?.post_id || "");
    return postId ? { route: "feed_post", target_id: postId } : null;
  }
  if (type === "feed_reaction") {
    const baseId = sourceId.split(":")[0];
    if (table === "community_posts") {
      return baseId ? { route: "feed_post", target_id: baseId } : null;
    }
    if (table === "community_post_comments") {
      const row = await fetchSourceRow(table, baseId, "post_id");
      const postId = String(row?.post_id || "");
      return postId ? { route: "feed_post", target_id: postId } : null;
    }
  }
  if (type === "birthday") {
    const row = await fetchSourceRow("birthday_greetings", sourceId, "payload");
    const payload = row?.payload && typeof row.payload === "object" ? row.payload as Record<string, unknown> : {};
    const postId = String(payload.feedPostId || payload.postId || "");
    return postId ? { route: "feed_post", target_id: postId } : null;
  }
  if (type === "announcement" && table === "announcements") {
    return sourceId ? { route: "announcements", target_id: sourceId } : null;
  }
  return null;
}

async function deleteInvalidTokens(ids: string[]): Promise<void> {
  if (ids.length === 0) return;
  const query = new URLSearchParams({ id: `in.(${ids.join(",")})` });
  const response = await fetch(`${SUPABASE_URL}/rest/v1/user_fcm_tokens?${query.toString()}`, {
    method: "DELETE",
    headers: {
      apikey: SERVICE_ROLE_KEY,
      Authorization: `Bearer ${SERVICE_ROLE_KEY}`,
      "Accept-Profile": "empyr_app",
      "Content-Profile": "empyr_app",
      Prefer: "return=minimal",
    },
  });
  if (!response.ok) throw new Error(`Invalid FCM token cleanup failed (HTTP ${response.status})`);
}

async function sendFcmToken(
  token: string,
  item: Record<string, unknown>,
  serviceAccount: Record<string, string>,
  accessToken: string,
): Promise<"sent" | "unregistered"> {
  const type = String(item.notification_type || "general");
  const title = String(item.title || "EMPYR CONNECT");
  const body = String(item.body || "");
  const navigation = await resolveNavigation(item);
  const response = await fetch(
    `https://fcm.googleapis.com/v1/projects/${encodeURIComponent(serviceAccount.project_id)}/messages:send`,
    {
      method: "POST",
      headers: {
        Authorization: `Bearer ${accessToken}`,
        "Content-Type": "application/json",
      },
      body: JSON.stringify({
        message: {
          token,
          data: {
            title,
            body,
            type,
            route: navigation?.route || "home",
            target_id: navigation?.target_id || "",
            notification_id: String(item.id || item.source_id || ""),
          },
          android: {
            priority: "HIGH",
          },
        },
      }),
    },
  );
  const result = await response.json().catch(() => null);
  if (response.ok) return "sent";
  const details = Array.isArray(result?.error?.details) ? result.error.details : [];
  const fcmError = details.find((d: Record<string, unknown>) =>
    String(d?.["@type"] || "").includes("google.firebase.fcm.v1.FcmError")
  );
  if (fcmError?.errorCode === "UNREGISTERED" || result?.error?.status === "NOT_FOUND") {
    return "unregistered";
  }
  throw new Error(String(result?.error?.message || `FCM send failed (HTTP ${response.status})`));
}

async function dispatchItem(
  item: Record<string, unknown>,
  serviceAccount: Record<string, string>,
  accessToken: string,
): Promise<void> {
  const tokens = await fetchUserTokens(String(item.user_id || ""));
  if (tokens.length === 0) return;
  const invalidIds: string[] = [];
  let transientError: string | null = null;
  const outboxId = Number(item.id);
  for (const row of tokens) {
    let claimed = false;
    try {
      claimed = await supabaseRpc("claim_empyr_push_device_delivery", {
        p_outbox_id: outboxId,
        p_token_id: row.id,
      }) === true;
    } catch (error) {
      transientError = error instanceof Error ? error.message : "FCM delivery claim failed";
      continue;
    }
    if (!claimed) continue;

    try {
      const status = await sendFcmToken(row.token, item, serviceAccount, accessToken);
      if (status === "unregistered") invalidIds.push(row.id);
      await completeRpc("complete_empyr_push_device_delivery", {
        p_outbox_id: outboxId,
        p_token_id: row.id,
        p_success: true,
        p_error: null,
      });
    } catch (error) {
      const message = error instanceof Error ? error.message : "FCM delivery failed";
      try {
        await completeRpc("complete_empyr_push_device_delivery", {
          p_outbox_id: outboxId,
          p_token_id: row.id,
          p_success: false,
          p_error: message.slice(0, 500),
        });
      } catch (completionError) {
        console.error("Unable to record device delivery result", {
          outboxId,
          tokenId: row.id,
          message: completionError instanceof Error ? completionError.message : "unknown",
        });
      }
      transientError = message;
    }
  }
  await deleteInvalidTokens(invalidIds);
  if (transientError) throw new Error(transientError);
}

Deno.serve(async (req: Request) => {
  if (req.method === "OPTIONS") return new Response("ok", { headers: CORS });
  if (req.method !== "POST") return json({ error: "Method not allowed" }, 405);
  try {
    if (!SUPABASE_URL || !SERVICE_ROLE_KEY) {
      return json({ error: "Supabase server credentials are not configured" }, 500);
    }
    const match = (req.headers.get("Authorization") ?? "").match(/^Bearer\s+(.+)$/i);
    if (!match) return json({ error: "Dispatcher authorization required" }, 401);
    const verified = await supabaseRpc("verify_empyr_push_dispatch_secret", { p_secret: match[1] });
    if (verified !== true) return json({ error: "Dispatcher authorization failed" }, 401);

    const serviceAccountJson = Deno.env.get("FCM_SERVICE_ACCOUNT_JSON");
    if (!serviceAccountJson) {
      return json({ error: "FCM service-account secret is not configured" }, 503);
    }
    let serviceAccount: Record<string, string>;
    try {
      serviceAccount = JSON.parse(serviceAccountJson);
    } catch {
      return json({ error: "FCM service-account secret is not valid JSON" }, 503);
    }
    if (serviceAccount.project_id !== "gen-lang-client-0921431379") {
      return json({ error: "FCM service-account project does not match EMPYR CONNECT" }, 503);
    }
    const accessToken = await getGoogleAccessToken(serviceAccount);
    const batch = await supabaseRpc("claim_empyr_push_notifications", { p_limit: 100 });
    if (!Array.isArray(batch) || batch.length === 0) {
      return json({ ok: true, processed: 0, failed: 0 });
    }

    let processed = 0;
    let failed = 0;
    for (const item of batch as Array<Record<string, unknown>>) {
      const id = Number(item.id);
      try {
        await dispatchItem(item, serviceAccount, accessToken);
        await completeRpc("complete_empyr_push_notification", {
          p_id: id,
          p_success: true,
          p_error: null,
        });
        processed += 1;
      } catch (error) {
        const message = error instanceof Error ? error.message : "Push delivery failed";
        console.error("Push outbox delivery failed", { outboxId: id, message });
        await completeRpc("complete_empyr_push_notification", {
          p_id: id,
          p_success: false,
          p_error: message.slice(0, 500),
        });
        failed += 1;
      }
    }
    return json({ ok: true, processed, failed });
  } catch (error) {
    console.error("Push dispatcher failed", error instanceof Error ? error.message : "unknown");
    return json({ error: "Push dispatch failed" }, 500);
  }
});
