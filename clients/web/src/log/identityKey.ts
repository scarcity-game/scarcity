// A list key for an item that carries no id of its own: the object is its identity.
const keys = new WeakMap<object, number>();
let next = 0;

/** A number that stays the same for this object and differs for every other one. */
export function identityKey(item: object): number {
  let key = keys.get(item);
  if (key === undefined) {
    key = next++;
    keys.set(item, key);
  }
  return key;
}
