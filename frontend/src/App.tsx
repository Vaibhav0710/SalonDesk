import { QueryClient, QueryClientProvider } from "@tanstack/react-query";
import type { ReactNode } from "react";
import {
  BrowserRouter,
  Navigate,
  Route,
  Routes,
  useLocation,
} from "react-router-dom";
import { useMe } from "./api/auth";
import { ChangePasswordPage } from "./pages/owner/ChangePasswordPage";
import { LoginPage } from "./pages/owner/LoginPage";
import { ServicesPage } from "./pages/owner/ServicesPage";

const queryClient = new QueryClient({
  defaultOptions: {
    queries: {
      staleTime: 30_000,
    },
  },
});

function RequireAuth({
  allowPasswordChange = false,
  children,
}: {
  allowPasswordChange?: boolean;
  children: ReactNode;
}) {
  const location = useLocation();
  const me = useMe();

  if (me.isLoading) {
    return (
      <main style={{ padding: "24px", textAlign: "center" }}>
        Checking session...
      </main>
    );
  }

  if (me.isError || !me.data) {
    return (
      <Navigate to="/app/login" state={{ from: location.pathname }} replace />
    );
  }

  if (me.data.mustChangePassword && !allowPasswordChange) {
    return <Navigate to="/app/password" replace />;
  }

  return <>{children}</>;
}

function LoginRoute() {
  const me = useMe();

  if (me.data) {
    if (me.data.mustChangePassword) {
      return <Navigate to="/app/password" replace />;
    }
    return <Navigate to="/app/services" replace />;
  }

  return <LoginPage />;
}

export function AppRoutes() {
  return (
    <Routes>
      <Route path="/app/login" element={<LoginRoute />} />
      <Route
        path="/app/password"
        element={
          <RequireAuth allowPasswordChange>
            <ChangePasswordPage />
          </RequireAuth>
        }
      />
      <Route
        path="/app/services"
        element={
          <RequireAuth>
            <ServicesPage />
          </RequireAuth>
        }
      />
      <Route path="*" element={<Navigate to="/app/services" replace />} />
    </Routes>
  );
}

export function App() {
  return (
    <QueryClientProvider client={queryClient}>
      <BrowserRouter>
        <AppRoutes />
      </BrowserRouter>
    </QueryClientProvider>
  );
}

export default App;
