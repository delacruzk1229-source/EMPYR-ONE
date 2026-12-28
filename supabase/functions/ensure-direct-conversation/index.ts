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
    const creatorUid = typeof payload.sub === "string" ? payload.sub : "";
    if (!creatorUid || creatorUid.length > 128) return json({ error: "Invalid Firebase identity" }, 401);

    const body = await req.json().catch(() => null);
    const conversationId = typeof body?.conversationId === "string" ? body.conversationId.trim() : "";
    const participantUids = Array.isArray(body?.participantUids)
      ? body.participantUids.filter((v: unknown): v is string => typeof v === "string").map((v: string) => v.trim())
      : [];
    const selfIdDigest = await crypto.subtle.digest(
      "SHA-256",
      new TextEncoder().encode(creatorUid),
    );
    const selfIdSuffix = Array.from(new Uint8Array(selfIdDigest))
      .slice(0, 16)
      .map((byte) => byte.toString(16).padStart(2, "0"))
      .join("");
    const isSelfChat = participantUids.length === 1 &&
      participantUids[0] === creatorUid &&
      conversationId === `self_${selfIdSuffix}`;
    const isDirectChat = /^conv_[A-Za-z0-9_-]{1,120}$/.test(conversationId) &&
      participantUids.length === 2 && new Set(participantUids).size === 2 &&
      participantUids.includes(creatorUid);
    if ((!isSelfChat && !isDirectChat) ||
        participantUids.some((uid: string) => !uid || uid.length > 128)) {
      return json({ error: "Invalid direct conversation details" }, 400);
    }

    const url = Deno.env.get("SUPABASE_URL");
    const key = Deno.env.get("SUPABASE_SERVICE_ROLE_KEY");
    if (!url || !key) return json({ error: "Server credentials are not configured" }, 500);

    if (isSelfChat) {
      const profileUrl = new URL(`${url}/rest/v1/member_profiles`);
      profileUrl.searchParams.set("user_id", `eq.${creatorUid}`);
      profileUrl.searchParams.set("select", "payload,membership_status,role");
      const profileResponse = await fetch(profileUrl, {
        headers: { apikey: key, Authorization: `Bearer ${key}`, "Accept-Profile": "empyr_app" },
      });
      const profiles = profileResponse.ok ? await profileResponse.json().catch(() => []) : [];
      const profile = Array.isArray(profiles) ? profiles[0] : null;
      if (!profile || !(["ACTIVE", "HONORARY"].includes(profile.membership_status) || profile.role === "ADMIN")) {
        return json({ error: "Only approved members can create a personal chat" }, 403);
      }
      const profilePayload = profile.payload && typeof profile.payload === "object" ? profile.payload : {};
      const screenName = String(profilePayload.empyrScreenName || profilePayload.fullName || profilePayload.displayName || "EMPYR Member").trim().slice(0, 100);
      const initials = String(profilePayload.avatarInitials || screenName.slice(0, 2).toUpperCase() || "EM").slice(0, 4);
      const photoData = typeof profilePayload.photoData === "string" ? profilePayload.photoData : "";
      const payload = {
        isGroup: false,
        groupName: null,
        groupPhotoData: null,
        createdByUid: creatorUid,
        participantUids: [creatorUid],
        participantNames: { [creatorUid]: screenName },
        participantInitials: { [creatorUid]: initials },
        participantPhotos: { [creatorUid]: photoData },
        lastMessage: "",
        lastSenderUid: "",
        unreadCounts: { [creatorUid]: 0 },
        readAtByUid: {},
        deletedFor: [],
        archivedFor: [],
        pinnedFor: [],
      };
      const existingUrl = new URL(`${url}/rest/v1/conversations`);
      existingUrl.searchParams.set("id", `eq.${conversationId}`);
      existingUrl.searchParams.set("select", "id,is_group,payload");
      const existingResponse = await fetch(existingUrl, {
        headers: { apikey: key, Authorization: `Bearer ${key}`, "Accept-Profile": "empyr_app" },
      });
      const existingRows = existingResponse.ok ? await existingResponse.json().catch(() => []) : [];
      if (!existingResponse.ok) return json({ error: "Personal chat could not be checked" }, 502);
      if (Array.isArray(existingRows) && existingRows.length > 0) {
        const existing = existingRows[0];
        const existingUids = existing?.payload?.participantUids;
        if (existing.is_group === true || !Array.isArray(existingUids) ||
            existingUids.length !== 1 || existingUids[0] !== creatorUid) {
          return json({ error: "Personal chat ID is already in use" }, 409);
        }
        const existingPayload = existing?.payload && typeof existing.payload === "object"
          ? existing.payload
          : {};
        const restoredPayload = {
          ...existingPayload,
          deletedFor: Array.isArray(existingPayload.deletedFor)
            ? existingPayload.deletedFor.filter((uid: unknown) => uid !== creatorUid)
            : [],
          archivedFor: Array.isArray(existingPayload.archivedFor)
            ? existingPayload.archivedFor.filter((uid: unknown) => uid !== creatorUid)
            : [],
        };
        const restoreUrl = new URL(`${url}/rest/v1/conversations`);
        restoreUrl.searchParams.set("id", `eq.${conversationId}`);
        const restoreResponse = await fetch(restoreUrl, {
          method: "PATCH",
          headers: {
            apikey: key,
            Authorization: `Bearer ${key}`,
            "Content-Type": "application/json",
            "Content-Profile": "empyr_app",
            "Prefer": "return=minimal",
          },
          body: JSON.stringify({ payload: restoredPayload, updated_at: new Date().toISOString() }),
        });
        if (!restoreResponse.ok) {
          return json({ error: "Personal chat could not be restored" }, 502);
        }
      } else {
        const createResponse = await fetch(`${url}/rest/v1/conversations`, {
          method: "POST",
          headers: {
            apikey: key,
            Authorization: `Bearer ${key}`,
            "Content-Type": "application/json",
            "Content-Profile": "empyr_app",
            "Prefer": "resolution=ignore-duplicates,return=minimal",
          },
          body: JSON.stringify({
            id: conversationId,
            is_group: false,
            created_by_uid: creatorUid,
            payload,
            created_at: new Date().toISOString(),
            updated_at: new Date().toISOString(),
          }),
        });
        if (!createResponse.ok) {
          console.error("Personal chat creation failed", createResponse.status);
          return json({ error: "Personal chat could not be created" }, 502);
        }
      }
      const participantResponse = await fetch(`${url}/rest/v1/conversation_participants`, {
        method: "POST",
        headers: {
          apikey: key,
          Authorization: `Bearer ${key}`,
          "Content-Type": "application/json",
          "Content-Profile": "empyr_app",
          "Prefer": "resolution=ignore-duplicates,return=minimal",
        },
        body: JSON.stringify([{
          conversation_id: conversationId,
          user_id: creatorUid,
          display_name: screenName,
          initials,
          photo_data: photoData,
          unread_count: 0,
          deleted_for: false,
          archived: false,
          pinned: false,
        }]),
      });
      if (!participantResponse.ok) {
        console.error("Personal chat participant setup failed", participantResponse.status);
        return json({ error: "Personal chat could not be prepared" }, 502);
      }
      const restoreParticipantUrl = new URL(`${url}/rest/v1/conversation_participants`);
      restoreParticipantUrl.searchParams.set("conversation_id", `eq.${conversationId}`);
      restoreParticipantUrl.searchParams.set("user_id", `eq.${creatorUid}`);
      const restoreParticipantResponse = await fetch(restoreParticipantUrl, {
        method: "PATCH",
        headers: {
          apikey: key,
          Authorization: `Bearer ${key}`,
          "Content-Type": "application/json",
          "Content-Profile": "empyr_app",
          "Prefer": "return=minimal",
        },
        body: JSON.stringify({ deleted_for: false, archived: false }),
      });
      if (!restoreParticipantResponse.ok) {
        return json({ error: "Personal chat could not be restored" }, 502);
      }
      return json({ ok: true, conversationId });
    }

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
