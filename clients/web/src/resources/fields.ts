/** `value[key]` if `value` is an object that has `key` itself, else undefined: the typed reader for a field of data no one has checked. */
export function field<T>(value: unknown, key: string): T | undefined {
  if (value && typeof value === 'object' && Object.hasOwn(value, key)) {
    return (value as Record<string, T>)[key];
  }
  return undefined;
}
