/** A typed reader for optional fields. */
export function field<T>(value: unknown, key: string): T | undefined {
  if (value && typeof value === 'object' && Object.hasOwn(value, key)) {
    return (value as Record<string, T>)[key];
  }
  return undefined;
}

/** A typed reader for an optional object field. */
export function objectField(value: unknown, key: string): Record<string, unknown> | undefined {
  const result = field<unknown>(value, key);
  return result && typeof result === 'object' ? (result as Record<string, unknown>) : undefined;
}
