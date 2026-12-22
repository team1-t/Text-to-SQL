export interface chatSummary {
  id: string;
  title: string
}
export interface ChatPage {
  items: chatSummary[];
  nextCursor: string | null;
}
