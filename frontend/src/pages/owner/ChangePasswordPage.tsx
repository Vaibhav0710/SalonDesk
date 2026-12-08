import { useState, type FormEvent } from "react";
import { useNavigate } from "react-router-dom";
import { useChangePassword, useLogout } from "../../api/auth";
import { ApiError } from "../../api/client";
import styles from "./owner.module.css";

const MIN_PASSWORD_LENGTH = 10;

export function ChangePasswordPage() {
  const navigate = useNavigate();
  const changePassword = useChangePassword();
  const logout = useLogout();
  const [currentPassword, setCurrentPassword] = useState("");
  const [newPassword, setNewPassword] = useState("");
  const [confirmPassword, setConfirmPassword] = useState("");
  const [clientError, setClientError] = useState<string | null>(null);

  const handleSubmit = async (event: FormEvent<HTMLFormElement>) => {
    event.preventDefault();
    setClientError(null);

    if (newPassword.length < MIN_PASSWORD_LENGTH) {
      setClientError("New password must be at least 10 characters.");
      return;
    }
    if (newPassword !== confirmPassword) {
      setClientError("New passwords do not match.");
      return;
    }

    try {
      await changePassword.mutateAsync({ currentPassword, newPassword });
      navigate("/app/services", { replace: true });
    } catch {
      // Server error is displayed from changePassword.error below.
    }
  };

  const handleLogout = async () => {
    await logout.mutateAsync();
    navigate("/app/login", { replace: true });
  };

  const serverError =
    changePassword.error instanceof ApiError
      ? changePassword.error.message
      : changePassword.error
        ? "Could not update password. Please try again."
        : null;
  const errorMessage = clientError ?? serverError;

  return (
    <main className={styles.page}>
      <section className={styles.authCard}>
        <div>
          <p className={styles.brand}>SalonDesk</p>
          <h1 className={styles.title}>Change password</h1>
          <p className={styles.subtitle}>
            Choose a new password with at least 10 characters before continuing.
          </p>
        </div>

        {errorMessage && (
          <div role="alert" className={styles.alertError}>
            {errorMessage}
          </div>
        )}

        <form className={styles.form} onSubmit={handleSubmit}>
          <div className={styles.field}>
            <label htmlFor="current-password" className={styles.label}>
              Current password
            </label>
            <input
              id="current-password"
              type="password"
              autoComplete="current-password"
              required
              className={styles.input}
              value={currentPassword}
              onChange={(e) => setCurrentPassword(e.target.value)}
            />
          </div>

          <div className={styles.field}>
            <label htmlFor="new-password" className={styles.label}>
              New password
            </label>
            <input
              id="new-password"
              type="password"
              autoComplete="new-password"
              required
              minLength={MIN_PASSWORD_LENGTH}
              className={styles.input}
              value={newPassword}
              onChange={(e) => setNewPassword(e.target.value)}
            />
          </div>

          <div className={styles.field}>
            <label htmlFor="confirm-password" className={styles.label}>
              Confirm new password
            </label>
            <input
              id="confirm-password"
              type="password"
              autoComplete="new-password"
              required
              minLength={MIN_PASSWORD_LENGTH}
              className={styles.input}
              value={confirmPassword}
              onChange={(e) => setConfirmPassword(e.target.value)}
            />
          </div>

          <button
            type="submit"
            className={styles.buttonPrimary}
            disabled={changePassword.isPending}
          >
            {changePassword.isPending ? "Saving..." : "Update password"}
          </button>

          <button
            type="button"
            className={styles.buttonSecondary}
            onClick={handleLogout}
            disabled={logout.isPending}
          >
            Sign out
          </button>
        </form>
      </section>
    </main>
  );
}
