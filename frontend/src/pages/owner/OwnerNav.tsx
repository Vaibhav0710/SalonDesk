import { Link, useNavigate } from "react-router-dom";
import { useLogout } from "../../api/auth";
import styles from "./owner.module.css";

interface OwnerNavProps {
  active: "services" | "staff";
}

export function OwnerNav({ active }: OwnerNavProps) {
  const navigate = useNavigate();
  const logout = useLogout();

  const handleLogout = async () => {
    await logout.mutateAsync();
    navigate("/app/login", { replace: true });
  };

  return (
    <nav className={styles.navBar} aria-label="Owner navigation">
      <div className={styles.navLinks}>
        <Link
          to="/app/services"
          className={`${styles.navLink} ${
            active === "services" ? styles.navLinkActive : ""
          }`}
        >
          Services
        </Link>
        <Link
          to="/app/staff"
          className={`${styles.navLink} ${
            active === "staff" ? styles.navLinkActive : ""
          }`}
        >
          Staff
        </Link>
      </div>
      <button
        type="button"
        className={styles.buttonSecondary}
        onClick={handleLogout}
        disabled={logout.isPending}
      >
        Sign out
      </button>
    </nav>
  );
}
