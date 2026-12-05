'use server';

import { serverFetch } from '@/lib/server-fetch';
import { sendMailPath } from '@/features/emails/api/paths';
import {
  sendMailPayloadSchema,
  type SendMailPayload,
} from '@/features/emails/schemas/send-mail-schema';

/**
 * メールを送信する。
 *
 * バックエンド契約 (詳細は docs/openapi.yaml を参照):
 *   POST /api/v1/mailboxes/{mailboxId}/mails/send
 *   Request body: {
 *     to: string[];      // 宛先 (1件以上)
 *     cc: string[];      // Cc (0件可)
 *     bcc: string[];     // Bcc (0件可)
 *     subject: string;   // 件名
 *     body: string;      // 本文 (プレーンテキスト)
 *   }
 *   Response: 204 で成功。宛先が空・件名が空・アドレス不正の場合は 400。
 */
export async function sendMail(
  mailboxId: string,
  input: SendMailPayload,
): Promise<void> {
  // Server Action は公開エンドポイントのため、サーバー側でも再検証する
  const payload = sendMailPayloadSchema.parse(input);

  const res = await serverFetch(sendMailPath(mailboxId), {
    method: 'POST',
    headers: { 'Content-Type': 'application/json' },
    body: JSON.stringify(payload),
  });
  if (!res.ok) {
    throw new Error(`Failed to send mail: ${res.status}`);
  }
}
