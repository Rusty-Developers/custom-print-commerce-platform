import { useState, useEffect } from 'react'
import { useNavigate, Link } from 'react-router-dom'
import toast from 'react-hot-toast'
import api from '../api/axios'
import Logo from '../components/Logo'
import Spinner from '../components/Spinner'
import useSeo from '../hooks/useSeo'
import { normalizePhone, INDIAN_PHONE_RE, getSendOtpErrorMessage } from '../utils/phone'

export default function LoginPage() {
  useSeo(
    'Login — MK GROUP Printing',
    'Log in to your MK GROUP Printing account to view orders, track deliveries, and manage your profile.'
  )
  const navigate = useNavigate()
  const [phone, setPhone] = useState('')
  const [error, setError] = useState('')
  const [loading, setLoading] = useState(false)
  const [mounted, setMounted] = useState(false)
  const [notRegistered, setNotRegistered] = useState(false)

  useEffect(() => { const t = setTimeout(() => setMounted(true), 30); return () => clearTimeout(t) }, [])

  const validate = (candidate) => {
    const value = typeof candidate === 'string' ? candidate : phone
    if (!INDIAN_PHONE_RE.test(value)) {
      setError('Enter a valid 10-digit Indian mobile number')
      return false
    }
    setError('')
    return true
  }

  const handlePhoneChange = (e) => {
    setPhone(normalizePhone(e.target.value))
    setError('')
    setNotRegistered(false)
  }

  const handlePhonePaste = (e) => {
    e.preventDefault()
    setPhone(normalizePhone(e.clipboardData.getData('text')))
    setError('')
    setNotRegistered(false)
  }

  const handleSendOtp = async (e) => {
    e.preventDefault()
    const normalizedPhone = normalizePhone(phone)
    if (normalizedPhone !== phone) setPhone(normalizedPhone)
    if (!validate(normalizedPhone)) return
    setLoading(true)
    setNotRegistered(false)
    try {
      await api.post('/api/auth/send-otp', { phoneno: normalizedPhone })
      toast.success('OTP sent successfully!')
      navigate(`/verify-otp?phone=${normalizedPhone}`, { state: { otpSent: true } })
    } catch (err) {
      const status = err.response?.status
      if (status === 404) {
        setNotRegistered(true)
      } else {
        // 429 (cooldown / rate limit / daily cap), 502 (SMS failure), network error, etc.
        toast.error(getSendOtpErrorMessage(err))
      }
    } finally {
      setLoading(false)
    }
  }

  return (
    <div className="auth-page-cinema">
      {/* Cinematic background */}
      <div className="auth-bg-cinema" />

      <div className={`auth-panel-cinema${mounted ? ' auth-panel--visible' : ''}`}>
        {/* Left decorative strip */}
        <div className="auth-deco-strip" />

        <div className="auth-panel-body">
          {/* Header */}
          <div className="auth-header">
            <div className="auth-logo-wrap">
              <Logo size={22} />
            </div>
            <h1 className="auth-heading">Welcome Back</h1>
            <p className="auth-subheading">
              Enter your phone number to receive a secure OTP
            </p>
          </div>

          {/* Form */}
          <form onSubmit={handleSendOtp} noValidate className="auth-form">
            <div className="form-group">
              <label className="form-label" htmlFor="login-phone">Mobile Number</label>
              <div className="phone-input-wrap">
                <span className="phone-prefix">+91</span>
                <input
                  id="login-phone"
                  className={`form-input phone-input${error ? ' error' : ''}`}
                  type="tel"
                  placeholder="10-digit mobile number"
                  value={phone}
                  onChange={handlePhoneChange}
                  onPaste={handlePhonePaste}
                  onBlur={() => validate()}
                  autoComplete="tel"
                  inputMode="numeric"
                />
              </div>
              {error && <span className="form-error">{error}</span>}

              {/* ── Unregistered number callout ── */}
              {notRegistered && (
                <div className="not-registered-callout" role="alert">
                  <div className="nrc-icon">🙋</div>
                  <div className="nrc-body">
                    <p className="nrc-title">No account found for this number</p>
                    <p className="nrc-desc">Looks like you haven't signed up yet. Create a free account to get started!</p>
                    <Link to={`/register?phone=${phone}`} className="nrc-cta-btn">
                      Create Account →
                    </Link>
                  </div>
                </div>
              )}
            </div>

            <button
              type="submit"
              className="btn btn-primary btn-full auth-submit-btn"
              id="send-otp-btn"
              disabled={loading}
            >
              {loading ? <Spinner size="sm" white /> : <>Send OTP <span style={{ marginLeft: 4 }}>→</span></>}
            </button>
          </form>

          {/* Divider */}
          <div className="auth-divider">
            <div className="auth-divider-line" />
            <span className="auth-divider-text">NEW HERE?</span>
            <div className="auth-divider-line" />
          </div>

          <Link to="/register" className="auth-alt-btn">
            Create a Free Account
          </Link>

          <p className="auth-footnote">
            🔒 Your number is secured with end-to-end OTP encryption
          </p>
        </div>
      </div>
    </div>
  )
}
