/**
 * Strip spaces, dashes, and leading "+91" country code, returning at most 10 digits.
 */
export function normalizePhone(raw) {
  if (typeof raw !== 'string') return ''
  return raw
    .replace(/[\s-]/g, '')
    .replace(/^\+91/, '')
    .replace(/\D/g, '')
    .slice(0, 10)
}

export const INDIAN_PHONE_RE = /^[6-9][0-9]{9}$/

/**
 * Map a /api/auth/send-otp error strictly by HTTP status code (never by message text).
 */
export function getSendOtpErrorMessage(err) {
  const status = err?.response?.status
  const serverMessage =
    typeof err?.response?.data?.message === 'string'
      ? err.response.data.message.trim()
      : ''

  if (status === 404) {
    return serverMessage || 'No account found for this number'
  }
  if (status === 429) {
    return serverMessage || 'Please wait before requesting another OTP'
  }
  // 502 (SMS provider failed), network error, or any other unexpected failure
  return 'Could not send OTP. Please try again.'
}
