import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { useLogin } from "../../api/auth";
import { ApiError } from "../../api/client";
import styles from "./owner.module.css";

export function LoginPage() {
  const navigate = useNavigate();
  const login = useLogin();
  const [email, setEmail] = useState("");
  const [password, setPassword] = useState("");

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    try {
      const me = await login.mutateAsync({ email, password });
      if (me.mustChangePassword) {
        navigate("/app/password", { replace: true });
      } else {
        navigate("/app/services", { replace: true });
      }
    } catch {
      // Error state is rendered from login.error below.
    }
  };

  const errorMessage =
    login.error instanceof ApiError
      ? login.error.message
      : login.error
        ? "Could not sign in. Please try again."
        : null;

  return (
    <main className={styles.page}>
      <section className={styles.authCard}>
        <div>
          <p className={styles.brand}>SalonDesk</p>
          <h1 className={styles.title}>Owner sign in</h1>
          <p className={styles.subtitle}>
            Sign in with the email and password for your salon.
          </p>
        </div>

        {errorMessage && (
          <div role="alert" className={styles.alertError}>
            {errorMessage}
          </div>
        )}

        <form className={styles.form} onSubmit={handleSubmit}>
          <div className={styles.field}>
            <label htmlFor="login-email" className={styles.label}>
              Email
            </label>
            <input
              id="login-email"
              type="email"
              autoComplete="email"
              required
              className={styles.input}
              value={email}
              onChange={(e) => setEmail(e.target.value)}
            />
          </div>

          <div className={styles.field}>
            <label htmlFor="login-password" className={styles.label}>
              Password
            </label>
            <input
              id="login-password"
              type="password"
              autoComplete="current-password"
              required
              className={styles.input}
              value={password}
              onChange={(e) => setPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            className={styles.buttonPrimary}
            disabled={login.isPending}
          >
            {login.isPending ? "Signing in..." : "Sign in"}
          </button>
        </form>
      </section>
    </main>
  );
}
