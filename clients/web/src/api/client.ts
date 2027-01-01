import { reportRestError } from '../log/clientMessages.ts';
import { textField } from '../resources/fields.ts';

// A small typed HTTP client for the Scarcity services.
//
// Always same-origin relative URLs (`/api/<service>/...`): in production the
// Gateway routes them, in dev Vite proxies them. Errors are RFC 7807
// `application/problem+json`; they are parsed into an `ApiError`.

/** One entry of the `errors` extension the auth service adds to 400 problems. */
export interface ProblemFieldError {
  field: string;
  message: string;
}

/**
 * - `http`: the server answered with a non-2xx status (`status` is set).
 * - `network`: no response at all (offline, DNS, connection refused, CORS...).
 * - `invalid-response`: a 2xx response whose body was not the expected JSON.
 */
export type ApiErrorKind = 'http' | 'network' | 'invalid-response';

export const NETWORK_ERROR_MESSAGE =
  'Could not reach the server. Check your connection and try again.';

export class ApiError extends Error {
  readonly kind: ApiErrorKind;
  /** HTTP status, or 0 when there was no response (`kind === 'network'`). */
  readonly status: number;
  /** problem+json `type`, `title` and `detail`, when the body had them. */
  readonly type?: string;
  readonly title?: string;
  readonly detail?: string;
  /** problem+json `errors` extension (field-level validation messages), if any. */
  readonly fieldErrors: ProblemFieldError[];
  /** The whole parsed problem body, for extension members not modelled above. */
  readonly problem?: Record<string, unknown>;
  /** The seconds of a `Retry-After` header, if the response had one. */
  readonly retryAfter?: number;

  constructor(init: {
    kind: ApiErrorKind;
    status: number;
    message?: string;
    problem?: Record<string, unknown>;
    retryAfter?: number;
    cause?: unknown;
  }) {
    const problem = init.problem;
    const title = stringField(problem, 'title');
    const detail = stringField(problem, 'detail');
    super(init.message ?? detail ?? title ?? `HTTP ${init.status}`, { cause: init.cause });
    this.name = 'ApiError';
    this.kind = init.kind;
    this.status = init.status;
    this.type = stringField(problem, 'type');
    this.title = title;
    this.detail = detail;
    this.fieldErrors = parseFieldErrors(problem?.['errors']);
    this.problem = problem;
    this.retryAfter = init.retryAfter;
  }

  /** The world's `{"error": "…"}` of a refused request, if it said one. */
  get worldError(): string | undefined {
    return textField(this.problem, 'error') || undefined;
  }

  /**
   * What to tell the user: the problem `detail`, else its `title`, else a generic message.
   * `unauthorized` replaces the generic one for a 401 without detail.
   */
  userMessage(unauthorized?: string): string {
    switch (this.kind) {
      case 'network':
        return NETWORK_ERROR_MESSAGE;
      case 'invalid-response':
        return 'The server sent an unexpected response. Please try again.';
      case 'http':
        return this.refusalMessage(unauthorized);
    }
  }

  private refusalMessage(unauthorized: string | undefined): string {
    if (this.detail) return this.detail;
    if (this.status === 401 && unauthorized) return unauthorized;
    if (this.title) return this.title;
    return `Something went wrong (HTTP ${this.status}). Please try again.`;
  }

  /** What the Client tab says went wrong. */
  report(): string {
    switch (this.kind) {
      case 'network':
        return 'the server could not be reached';
      case 'invalid-response':
        return 'the response was not valid JSON';
      case 'http': {
        const problem = [this.title, this.detail].filter((part) => part !== undefined).join(': ');
        return `HTTP ${this.status}${problem === '' ? '' : ` ${problem}`}`;
      }
    }
  }
}

export function isApiError(err: unknown): err is ApiError {
  return err instanceof ApiError;
}

export interface RequestOptions {
  method?: 'GET' | 'POST' | 'PUT' | 'PATCH' | 'DELETE';
  /** Serialised as JSON. */
  body?: unknown;
  /** Sent as `Authorization: Bearer <token>` when set. */
  token?: string | null;
  signal?: AbortSignal;
  /**
   * Sent as `If-None-Match` (pass the quoted ETag, e.g. `"41"`). A 304 answer
   * then resolves to `undefined` instead of throwing: "keep what you have".
   */
  ifNoneMatch?: string;
}

/**
 * Sends a JSON request and returns the parsed JSON body (undefined for 204).
 * Throws `ApiError` for non-2xx responses, network failures and unparseable
 * success bodies. An abort is rethrown as-is (a DOMException named AbortError).
 */
export async function apiRequest<T>(path: string, options: RequestOptions = {}): Promise<T> {
  try {
    return await perform<T>(path, options);
  } catch (err) {
    // Never a token or a header, and no query string.
    if (isApiError(err))
      reportRestError(`${methodOf(options)} ${path.split(/[?#]/)[0]}: ${err.report()}`);
    throw err;
  }
}

function methodOf({ method, body }: RequestOptions): string {
  return method ?? (body === undefined ? 'GET' : 'POST');
}

async function perform<T>(path: string, options: RequestOptions): Promise<T> {
  const response = await send(path, options);
  if (response.status === 304 && options.ifNoneMatch) {
    return undefined as T;
  }
  if (!response.ok) {
    throw new ApiError({
      kind: 'http',
      status: response.status,
      problem: await readProblem(response),
      retryAfter: retryAfterOf(response),
    });
  }
  if (response.status === 204) {
    return undefined as T;
  }
  return readJson<T>(response);
}

// Our services send seconds, never the header's date form.
function retryAfterOf(response: Response): number | undefined {
  const value = response.headers.get('Retry-After') ?? '';
  return /^\d+$/.test(value) ? Number(value) : undefined;
}

function buildHeaders(options: RequestOptions): Headers {
  const headers = new Headers({ Accept: 'application/json, application/problem+json' });
  if (options.body !== undefined) {
    headers.set('Content-Type', 'application/json');
  }
  if (options.ifNoneMatch) {
    headers.set('If-None-Match', options.ifNoneMatch);
  }
  if (options.token) {
    headers.set('Authorization', `Bearer ${options.token}`);
  }
  return headers;
}

async function send(path: string, options: RequestOptions): Promise<Response> {
  try {
    return await fetch(path, {
      method: methodOf(options),
      headers: buildHeaders(options),
      body: options.body === undefined ? undefined : JSON.stringify(options.body),
      signal: options.signal,
    });
  } catch (err) {
    if (isAbortError(err)) throw err;
    throw new ApiError({ kind: 'network', status: 0, message: 'Network error', cause: err });
  }
}

async function readJson<T>(response: Response): Promise<T> {
  try {
    return (await response.json()) as T;
  } catch (err) {
    if (isAbortError(err)) throw err;
    throw new ApiError({
      kind: 'invalid-response',
      status: response.status,
      message: 'Response was not valid JSON',
      cause: err,
    });
  }
}

function nameField(record: Record<string, unknown> | undefined, key: string): string | undefined {
  const value = record?.[key];
  return typeof value === 'string' ? value : undefined;
}

export function isAbortError(err: unknown): boolean {
  return (
    typeof err === 'object' &&
    err !== null &&
    nameField(err as Record<string, unknown>, 'name') === 'AbortError'
  );
}

// Reads a problem+json (or any JSON object) error body. Anything else (an
// HTML error page from a proxy, an empty body) yields undefined.
async function readProblem(response: Response): Promise<Record<string, unknown> | undefined> {
  const contentType = response.headers.get('Content-Type') ?? '';
  if (!/[/+]json\b/i.test(contentType)) return undefined;
  try {
    const body: unknown = await response.json();
    if (typeof body !== 'object' || body === null || Array.isArray(body)) return undefined;
    return withDefaultType(body as Record<string, unknown>, contentType);
  } catch {
    return undefined;
  }
}

// RFC 9457: a problem without `type` is `about:blank`. Spring 7 leaves the default out.
function withDefaultType(
  body: Record<string, unknown>,
  contentType: string,
): Record<string, unknown> {
  const isProblem = /^application\/problem\+json\b/i.test(contentType);
  return isProblem && body.type === undefined ? { type: 'about:blank', ...body } : body;
}

function stringField(record: Record<string, unknown> | undefined, key: string): string | undefined {
  const value = record?.[key];
  return typeof value === 'string' && value.trim() !== '' ? value : undefined;
}

function parseFieldErrors(value: unknown): ProblemFieldError[] {
  if (!Array.isArray(value)) return [];
  return value.flatMap((entry: unknown) => {
    if (typeof entry !== 'object' || entry === null) return [];
    const { field, message } = entry as Record<string, unknown>;
    return typeof field === 'string' && typeof message === 'string' ? [{ field, message }] : [];
  });
}

/**
 * A user-facing message for an error from `apiRequest` (`ApiError.userMessage`), or for any other.
 * `unauthorized` is for a 401 without detail (e.g. "Invalid username or password").
 */
export function errorMessage(err: unknown, options: { unauthorized?: string } = {}): string {
  return isApiError(err)
    ? err.userMessage(options.unauthorized)
    : 'Something went wrong. Please try again.';
}

/** The world's `{"error": "…"}` of a refused request, else the client's usual wording. */
export function worldErrorMessage(err: unknown): string {
  return (isApiError(err) ? err.worldError : undefined) ?? errorMessage(err);
}
