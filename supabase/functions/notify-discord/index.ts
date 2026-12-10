// Supabase Edge Function: notify-discord
// Deploy: supabase functions deploy notify-discord
// Set secret: supabase secrets set DISCORD_WEBHOOK_URL="https://discord.com/api/webhooks/..."
// Then create a Database Webhook in Supabase Dashboard on table `devices` (INSERT, UPDATE) pointing to this function.

import { serve } from "https://deno.land/std@0.168.0/http/server.ts";

serve(async (req) => {
  try {
    const webhookUrl = Deno.env.get("DISCORD_WEBHOOK_URL");
    if (!webhookUrl) {
      return new Response("Missing DISCORD_WEBHOOK_URL secret", { status: 500 });
    }

    const payload = await req.json();
    const record = payload?.record;
    const oldRecord = payload?.old_record;

    if (!record) {
      return new Response("No record in payload", { status: 200 });
    }

    // Notify on new install OR when a payment proof becomes pending
    const isNewInstall = payload?.type === "INSERT" && record.status === "trial";
    const isNewPaymentProof =
      record.status === "pending" && oldRecord?.status !== "pending";

    if (!isNewInstall && !isNewPaymentProof) {
      return new Response("Ignored event", { status: 200 });
    }

    const discordBody = isNewPaymentProof
      ? {
          content: `New payment proof received for **${record.device_code}**`,
          embeds: [
            {
              title: "GigWake Payment Proof",
              color: 3447003,
              fields: [
                { name: "Device Code", value: record.device_code, inline: true },
                {
                  name: "Method",
                  value: record.payment_method || "Unknown",
                  inline: true,
                },
                {
                  name: "Sender Number",
                  value: record.sender_number || "Not provided",
                  inline: true,
                },
              ],
              image: record.proof_url ? { url: record.proof_url } : undefined,
              timestamp: new Date().toISOString(),
            },
          ],
        }
      : {
          content: `New GigWake install: **${record.device_code}** (trial started)`,
        };

    const res = await fetch(webhookUrl, {
      method: "POST",
      headers: { "Content-Type": "application/json" },
      body: JSON.stringify(discordBody),
    });

    return new Response(`Discord status: ${res.status}`, { status: 200 });
  } catch (err) {
    return new Response(`Error: ${String(err)}`, { status: 500 });
  }
});
