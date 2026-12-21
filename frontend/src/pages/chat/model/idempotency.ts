export class IdempotencyKeys {
  private readonly keys = new Map<string, string>();

  get(operation: string): string {
    const key = this.keys.get(operation) ?? crypto.randomUUID();
    this.keys.set(operation, key);
    return key;
  }

  complete(operation: string): void {
    this.keys.delete(operation);
  }
}
