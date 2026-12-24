/** `value[key]` if `value` is an object that has `key` itself, else undefined: the typed reader for a field of data no one has checked. */
export function field<T>(value: unknown, key: string): T | undefined {
  if (value && typeof value === 'object' && Object.hasOwn(value, key)) {
    return (value as Record<string, T>)[key];
  }
  return undefined;
}

/** `value[key]` when it is a number, else undefined. */
export function numberField(value: unknown, key: string): number | undefined {
  const found = field<unknown>(value, key);
  return typeof found === 'number' ? found : undefined;
}
