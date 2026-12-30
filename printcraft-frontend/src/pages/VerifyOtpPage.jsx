import { useState, useEffect, useRef } from 'react'
import { useNavigate, useSearchParams, useLocation, Link } from 'react-router-dom'
import toast from 'react-hot-toast'
import api from '../api/axios'
import useStore from '../store/useStore'
import Logo from '../components/Logo'
import Spinner from '../components/Spinner'
import { normalizePhone, INDIAN_PHONE_RE, getSendOtpErrorMessage } from '../utils/phone'

const OTP_LENGTH = 6
const TIMER_SECS = 300 // 5 minutes
const RESEND_COOLDOWN_SECS = 45
const MAX_VERIFY_ATTEMPTS = 5

export default function VerifyOtpPage() {
  const navigate = useNavigate()
  const location = useLocation()
  const [searchParams] = useSearchParams()
  const phone    = normalizePhone(searchParams.get('phone') || '')
  const redirect = searchParams.get('redirect') || '/'
  const otpSentFromNav       = location.state?.otpSent
  const initialSendOtpError  = location.state?.sendOtpError || ''

  const setToken = useStore((s) => s.setToken)

  const [digits, setDigits]                   = useState(Array(OTP_LENGTH).fill(''))
  const [loading, setLoading]                 = useState(false)
  const [resending, setResending]             = useState(false)
  const [shake, setShake]                     = useState(false)
  const [timer, setTimer]                     = useState(otpSentFromNav === false ? 0 : TIMER_SECS)
  const [resendCooldown, setResendCooldown]   = useState(otpSentFromNav === true ? RESEND_COOLDOWN_SECS : 0)
  const [attempts, setAttempts]               = useState(0)
  const [tooManyAttempts, setTooManyAttempts] = useState(false)
  const [errorMessage, setErrorMessage]       = useState(initialSendOtpError)
  const [mounted, setMounted]                 = useState(false)
  const inputsRef = useRef([])
  const initialErrorToastedRef = useRef(false)

  useEffect(() => { const t = setTimeout(() => setMounted(true), 30); return () => clearTimeout(t) }, [])

  // Surface a send-otp error passed from RegisterPage once on mount
  useEffect(() => {
    if (initialSendOtpError && !initialErrorToastedRef.current) {
      initialErrorToastedRef.current = true
      toast.error(initialSendOtpError)
    }
  }, [initialSendOtpError])

  // OTP expiry countdown
  useEffect(() => {
    if (timer <= 0) return
    const t = setInterval(() => setTimer((p) => (p > 0 ? p - 1 : 0)), 1000)
    return () => clearInterval(t)
  }, [timer])

  // Resend cooldown countdown (45 seconds)
  useEffect(() => {
    if (resendCooldown <= 0) return
    const t = setInterval(() => setResendCooldown((p) => (p > 0 ? p - 1 : 0)), 1000)
    return () => clearInterval(t)
  }, [resendCooldown])

  const formatTimer = (s) => `${Math.floor(s / 60)}:${String(s % 60).padStart(2, '0')}`

  const handleDigitChange = (idx, val) => {
    const clean = val.replace(/\D/g, '').slice(-1)
    const next = [...digits]
    next[idx] = clean
    setDigits(next)
    if (clean && idx < OTP_LENGTH - 1) inputsRef.current[idx + 1]?.focus()
  }

  const handleKeyDown = (idx, e) => {
    if (e.key === 'Backspace' && !digits[idx] && idx > 0) {
      inputsRef.current[idx - 1]?.focus()
    }
  }

  const handlePaste = (e) => {
    const pasted = e.clipboardData.getData('text').replace(/\D/g, '').slice(0, OTP_LENGTH)
    if (pasted.length === OTP_LENGTH) {
      setDigits(pasted.split(''))
      inputsRef.current[OTP_LENGTH - 1]?.focus()
    }
  }

  const isLocked = tooManyAttempts || attempts >= MAX_VERIFY_ATTEMPTS

  const handleVerify = async (e) => {
    e.preventDefault()
    if (isLocked) return
    if (!INDIAN_PHONE_RE.test(phone)) {
      toast.error('Enter a valid 10-digit Indian mobile number')
      return
    }
    const otp = digits.join('')
    if (!/^\d{6}$/.test(otp)) { toast.error('Enter the complete 6-digit OTP'); return }
    setLoading(true)
    setErrorMessage('')
    try {
      const res = await api.post('/api/auth/verify-otp', { phoneno: phone, otp })
      const token = res.data?.token
      if (!token) {
        const msg = 'Could not verify OTP. Please try again.'
        setErrorMessage(msg)
        toast.error(msg)
        return
      }
      setToken(token)
      toast.success('Login successful! Welcome to MK GROUP Printing 🎉')
      navigate(redirect, { replace: true })
    } catch (err) {
      if (!err.response) {
        const msg = 'Could not verify OTP. Please try again.'
        setErrorMessage(msg)
        toast.error(msg)
        return
      }

      const rawMsg = typeof err.response?.data?.message === 'string'
        ? err.response.data.message
        : ''
      const lowerMsg = rawMsg.toLowerCase()

      setShake(true)
      setTimeout(() => setShake(false), 600)
      setDigits(Array(OTP_LENGTH).fill(''))

      if (lowerMsg.includes('too many')) {
        setTooManyAttempts(true)
        setAttempts(MAX_VERIFY_ATTEMPTS)
        const msg = 'Too many wrong attempts. Request a new OTP.'
        setErrorMessage(msg)
        toast.error(msg)
        return
      }

      if (lowerMsg.includes('otp expired') || lowerMsg.includes('expired or not found')) {
        setTimer(0)
        const msg = 'OTP expired. Please request a new OTP.'
        setErrorMessage(msg)
        toast.error(msg)
        return
      }

      if (lowerMsg.includes('user not found')) {
        const msg = 'No account found for this number.'
        setErrorMessage(msg)
        toast.error(msg)
        return
      }

      const newAttempts = attempts + 1
      setAttempts(newAttempts)
      if (newAttempts >= MAX_VERIFY_ATTEMPTS) {
        setTooManyAttempts(true)
        const msg = 'Too many wrong attempts. Request a new OTP.'
        setErrorMessage(msg)
        toast.error(msg)
      } else {
        inputsRef.current[0]?.focus()
        const msg = lowerMsg.includes('invalid')
          ? 'Invalid OTP. Please check and try again.'
          : 'Incorrect OTP. Please try again.'
        setErrorMessage(msg)
        toast.error(msg)
      }
    } finally {
      setLoading(false)
    }
  }

  const handleResend = async () => {
    if (resendCooldown > 0 || resending) return
    if (!INDIAN_PHONE_RE.test(phone)) {
      toast.error('Enter a valid 10-digit Indian mobile number')
      return
    }
    setResending(true)
    try {
      await api.post('/api/auth/send-otp', { phoneno: phone })
      toast.success('New OTP sent!')
      setTimer(TIMER_SECS)
      setResendCooldown(RESEND_COOLDOWN_SECS)
      setAttempts(0)
      setTooManyAttempts(false)
      setErrorMessage('')
      setDigits(Array(OTP_LENGTH).fill(''))
      inputsRef.current[0]?.focus()
    } catch (err) {
      const status = err.response?.status
      const msg = getSendOtpErrorMessage(err)
      setErrorMessage(msg)
      toast.error(msg)
      if (status === 429) {
        setResendCooldown(RESEND_COOLDOWN_SECS)
      }
      // On 502 or network error, leave resendCooldown at 0 so the user can retry immediately.
    } finally {
      setResending(false)
    }
  }

  const resendBtnStyle = {
    background: 'none',
    border: 'none',
    padding: 0,
    font: 'inherit',
    opacity: resendCooldown > 0 || resending ? 0.5 : 1,
    cursor: resendCooldown > 0 || resending ? 'not-allowed' : 'pointer',
  }

  const filled = digits.filter(Boolean).length

  return (
    <div className="auth-page-cinema">
      <div className="auth-bg-cinema" />

      <div className={`auth-panel-cinema${mounted ? ' auth-panel--visible' : ''}`}>
        <div className="auth-deco-strip" />

        <div className="auth-panel-body">
          {/* Header */}
          <div className="auth-header">
            <div className="auth-logo-wrap">
              <Logo size={22} />
            </div>
            <h1 className="auth-heading">Verify OTP</h1>
            <p className="auth-subheading">
              Sent to <strong style={{ color: 'var(--text-dark)' }}>+91 {phone}</strong>&nbsp;
              <Link to="/login" style={{ color: 'var(--primary)', fontSize: '12.5px', fontWeight: 700 }}>Change</Link>
            </p>
          </div>

          {/* Progress bar */}
          <div className="otp-progress-bar">
            <div
              className="otp-progress-fill"
              style={{ width: `${(filled / OTP_LENGTH) * 100}%` }}
            />
          </div>

          <form onSubmit={handleVerify} noValidate>
            {/* OTP Inputs */}
            <div className={`otp-inputs${shake ? ' shake' : ''}`} onPaste={handlePaste}>
              {digits.map((d, i) => (
                <input
                  key={i}
                  ref={(el) => (inputsRef.current[i] = el)}
                  id={`otp-input-${i}`}
                  className="otp-input"
                  type="text"
                  inputMode="numeric"
                  pattern="[0-9]*"
                  maxLength={1}
                  value={d}
                  onChange={(e) => handleDigitChange(i, e.target.value)}
                  onKeyDown={(e) => handleKeyDown(i, e)}
                  autoFocus={i === 0}
                  disabled={isLocked}
                  aria-label={`OTP digit ${i + 1}`}
                  style={{
                    background: d ? 'linear-gradient(135deg, #fff5f5, #fff)' : 'var(--white)',
                    borderColor: d ? 'var(--primary)' : undefined,
                    boxShadow: d ? '0 0 0 2px rgba(192,57,43,0.08)' : undefined,
                  }}
                />
              ))}
            </div>

            {/* Timer & Resend */}
            <div className="otp-timer" style={{ marginBottom: 8 }}>
              {timer > 0 && (
                <div>
                  <span style={{ fontSize: 12 }}>OTP expires in</span>{' '}
                  <strong style={{ color: timer < 60 ? 'var(--primary)' : 'var(--text-dark)', fontVariantNumeric: 'tabular-nums' }}>
                    {formatTimer(timer)}
                  </strong>
                </div>
              )}
              <button
                type="button"
                className="otp-resend"
                onClick={handleResend}
                disabled={resendCooldown > 0 || resending}
                style={resendBtnStyle}
              >
                {resendCooldown > 0 ? `↺ Resend OTP (${resendCooldown}s)` : '↺ Resend OTP'}
              </button>
            </div>

            {isLocked ? (
              <div role="alert" style={{ textAlign: 'center', color: 'var(--primary)', fontSize: 13, marginBottom: 12, fontWeight: 500 }}>
                Too many wrong attempts.{' '}
                <button
                  type="button"
                  className="otp-resend"
                  onClick={handleResend}
                  disabled={resendCooldown > 0 || resending}
                  style={resendBtnStyle}
                >
                  {resendCooldown > 0 ? `Request a new OTP (${resendCooldown}s)` : 'Request a new OTP'}
                </button>
              </div>
            ) : errorMessage ? (
              <div role="alert" style={{ textAlign: 'center', color: 'var(--primary)', fontSize: 13, marginBottom: 12, fontWeight: 500 }}>
                {errorMessage}
              </div>
            ) : null}

            <button
              type="submit"
              className="btn btn-primary btn-full auth-submit-btn"
              id="verify-otp-btn"
              disabled={loading || isLocked || filled < OTP_LENGTH}
            >
              {loading ? <Spinner size="sm" white /> : 'Verify & Login'}
            </button>
          </form>

          <p className="auth-footnote">
            🔒 Your OTP is valid for 5 minutes only
          </p>
        </div>
      </div>
    </div>
  )
}
