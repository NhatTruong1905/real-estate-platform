import { useEffect, useRef, useState } from "react";
import { useAuth, useClerk, useSignIn } from "@clerk/react";
import {
  CLERK_OAUTH_RETURN_TO_KEY,
  CLERK_OAUTH_SAVE_PROPERTY_KEY,
  isClerkEnabled,
} from "../../config/clerk";

type SocialStrategy = "oauth_google" | "oauth_facebook";

interface ClerkSocialButtonsProps {
  disabled?: boolean;
  returnTo: string | null;
  saveProperty: string | null;
  onError: (message: string) => void;
}

export function ClerkSocialButtons(props: ClerkSocialButtonsProps) {
  if (!isClerkEnabled) {
    return (
      <SocialButtonsView
        disabled={Boolean(props.disabled)}
        loadingStrategy={null}
        onSelect={() => {
          props.onError("Đăng nhập Google/Facebook hiện chưa khả dụng. Vui lòng đăng nhập bằng tài khoản và mật khẩu.");
        }}
      />
    );
  }
  return <ClerkEnabledSocialButtons {...props} />;
}

function ClerkEnabledSocialButtons({
  disabled,
  returnTo,
  saveProperty,
  onError,
}: ClerkSocialButtonsProps) {
  const { signIn } = useSignIn();
  const { isLoaded } = useAuth();
  const clerk = useClerk();
  const submitting = useRef(false);
  const [loadingStrategy, setLoadingStrategy] = useState<SocialStrategy | null>(null);
  const [redirectDelayed, setRedirectDelayed] = useState(false);

  useEffect(() => {
    if (!loadingStrategy) return;
    const timer = window.setTimeout(() => {
      setRedirectDelayed(true);
      onError("Kết nối đăng nhập mất nhiều thời gian. Vui lòng tải lại trang và thử lại.");
    }, 20_000);
    return () => window.clearTimeout(timer);
  }, [loadingStrategy, onError]);

  async function handleSocialLogin(strategy: SocialStrategy) {
    if (disabled || submitting.current || !isLoaded) return;
    onError("");
    submitting.current = true;
    setRedirectDelayed(false);
    setLoadingStrategy(strategy);

    try {
      if (returnTo) {
        sessionStorage.setItem(CLERK_OAUTH_RETURN_TO_KEY, returnTo);
      } else {
        sessionStorage.removeItem(CLERK_OAUTH_RETURN_TO_KEY);
      }

      if (saveProperty) {
        sessionStorage.setItem(CLERK_OAUTH_SAVE_PROPERTY_KEY, saveProperty);
      } else {
        sessionStorage.removeItem(CLERK_OAUTH_SAVE_PROPERTY_KEY);
      }

      if (clerk.session) {
        // Keep navigation here: the default sign-out redirect would interrupt OAuth.
        await clerk.signOut(() => Promise.resolve());
      }

      const resetResult = await signIn.reset();
      if (resetResult.error) {
        onError("Không thể bắt đầu đăng nhập. Vui lòng tải lại trang và thử lại.");
        return;
      }

      const origin = window.location.origin;
      const result = await signIn.sso({
        strategy,
        redirectCallbackUrl: `${origin}/sso-callback`,
        redirectUrl: `${origin}/sso-callback?complete=1`,
      });

      if (result.error) {
        const providerName = strategy === "oauth_google" ? "Google" : "Facebook";
        onError(`Không thể đăng nhập bằng ${providerName}. Vui lòng thử lại.`);
      }
    } catch {
      const providerName = strategy === "oauth_google" ? "Google" : "Facebook";
      onError(`Không thể kết nối đăng nhập ${providerName}. Vui lòng thử lại.`);
    } finally {
      submitting.current = false;
      setLoadingStrategy(null);
    }
  }

  return (
    <>
      <SocialButtonsView
        disabled={Boolean(disabled) || !isLoaded}
        loadingStrategy={loadingStrategy}
        onSelect={handleSocialLogin}
      />
      {redirectDelayed && (
        <button type="button" className="button button-primary full" onClick={() => window.location.reload()}>
          Tải lại trang đăng nhập
        </button>
      )}
    </>
  );
}

function SocialButtonsView({
  disabled,
  loadingStrategy,
  onSelect,
}: {
  disabled: boolean;
  loadingStrategy: SocialStrategy | null;
  onSelect: (strategy: SocialStrategy) => void;
}) {
  const busy = disabled || loadingStrategy !== null;

  return (
    <div className="social-auth-section">
      <div className="auth-divider" role="separator">
        <span>hoặc tiếp tục với</span>
      </div>
      <div className="social-auth-group">
        <button
          type="button"
          className="social-auth-btn"
          disabled={busy}
          onClick={() => onSelect("oauth_google")}
        >
          <GoogleIcon />
          <span>{loadingStrategy === "oauth_google" ? "Đang chuyển hướng…" : "Google"}</span>
        </button>
        <button
          type="button"
          className="social-auth-btn"
          disabled={busy}
          onClick={() => onSelect("oauth_facebook")}
        >
          <FacebookIcon />
          <span>{loadingStrategy === "oauth_facebook" ? "Đang chuyển hướng…" : "Facebook"}</span>
        </button>
      </div>
      <div id="clerk-captcha" />
    </div>
  );
}

function GoogleIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
      <path
        fill="#4285F4"
        d="M23.49 12.27c0-.79-.07-1.54-.2-2.27H12v4.3h6.45a5.52 5.52 0 0 1-2.39 3.62v3h3.87c2.26-2.08 3.56-5.15 3.56-8.65z"
      />
      <path
        fill="#34A853"
        d="M12 24c3.24 0 5.95-1.07 7.93-2.9l-3.87-3c-1.07.72-2.44 1.15-4.06 1.15-3.12 0-5.77-2.11-6.72-4.95H1.28v3.09A12 12 0 0 0 12 24z"
      />
      <path
        fill="#FBBC05"
        d="M5.28 14.3a7.2 7.2 0 0 1 0-4.6V6.61H1.28a12 12 0 0 0 0 10.78l4-3.09z"
      />
      <path
        fill="#EA4335"
        d="M12 4.75c1.76 0 3.34.61 4.58 1.8l3.44-3.44C17.95 1.19 15.24 0 12 0A12 12 0 0 0 1.28 6.61l4 3.09C6.23 6.86 8.88 4.75 12 4.75z"
      />
    </svg>
  );
}

function FacebookIcon() {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" aria-hidden="true">
      <path
        fill="#1877F2"
        d="M24 12.07C24 5.41 18.63 0 12 0S0 5.41 0 12.07c0 6.02 4.39 11.01 10.13 11.93v-8.44H7.08v-3.49h3.05V9.41c0-3.02 1.79-4.69 4.53-4.69 1.31 0 2.68.24 2.68.24v2.96h-1.51c-1.49 0-1.95.93-1.95 1.88v2.27h3.33l-.53 3.49h-2.8V24C19.61 23.08 24 18.09 24 12.07z"
      />
    </svg>
  );
}
