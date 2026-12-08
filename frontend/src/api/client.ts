export class ApiError extends Error {
  readonly status: number;
  readonly code: string;

  constructor(status: number, code: string, message: string) {
    super(message);
    this.name = "ApiError";
    this.status = status;
    this.code = code;
  }
}

interface CsrfResponse {
  headerName: string;
  token: string;
}

interface ServerErrorBody {
  code?: unknown;
  message?: unknown;
}

const MUTATING_METHODS = new Set(["POST", "PUT", "PATCH", "DELETE"]);

let csrfHeaderName = "X-XSRF-TOKEN";
let csrfToken: string | null = null;

export function clearCsrfToken(): void {
  csrfToken = null;
}

export async function fetchCsrfToken(): Promise<string> {
  const response = await fetch("/api/auth/csrf", {
    method: "GET",
    credentials: "include",
  });
  if (!response.ok) {
    throw new ApiError(
      response.status,
      "CSRF_FETCH_FAILED",
      "Could not start a secure session. Please try again.",
    );
  }
  const data = (await response.json()) as CsrfResponse;
  csrfHeaderName = data.headerName || "X-XSRF-TOKEN";
  csrfToken = data.token;
  return csrfToken;
}

async function parseError(response: Response): Promise<ApiError> {
  try {
    const body = (await response.json()) as ServerErrorBody;
    const code = typeof body.code === "string" ? body.code : "REQUEST_FAILED";
    const message =
      typeof body.message === "string" && body.message.trim().length > 0
        ? body.message
        : "Something went wrong. Please try again.";
    return new ApiError(response.status, code, message);
  } catch {
    return new ApiError(
      response.status,
      "REQUEST_FAILED",
      "Something went wrong. Please try again.",
    );
  }
}

export async function apiFetch<T>(path: string, init: RequestInit = {}): Promise<T> {
  const method = (init.method ?? "GET").toUpperCase();
  const needsCsrf = MUTATING_METHODS.has(method);

  const send = async (tokenOverride?: string): Promise<Response> => {
    const headers = new Headers(init.headers);
    if (init.body !== undefined && !headers.has("Content-Type")) {
      headers.set("Content-Type", "application/json");
    }
    if (needsCsrf) {
      const token = tokenOverride ?? csrfToken ?? (await fetchCsrfToken());
      headers.set(csrfHeaderName, token);
    }
    return fetch(path, {
      ...init,
      method,
      credentials: "include",
      headers,
    });
  };

  let response = await send();
  if (response.status === 403 && needsCsrf) {
    const error = await parseError(response);
    if (error.code === "CSRF_TOKEN_INVALID") {
      clearCsrfToken();
      const freshToken = await fetchCsrfToken();
      response = await send(freshToken);
    } else {
      throw error;
    }
  }

  if (!response.ok) {
    throw await parseError(response);
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return (await response.json()) as T;
}
