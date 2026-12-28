import { TestBed } from '@angular/core/testing';
import { LaneMessage } from '../api/lanes';
import { LaneFeed } from './lane-feed';

class FakeSocket {
  static readonly CONNECTING = 0;
  static readonly OPEN = 1;
  static readonly CLOSING = 2;
  static readonly CLOSED = 3;
  static opened: FakeSocket[] = [];

  readyState = FakeSocket.CONNECTING;
  binaryType = 'blob';
  frames: string[] = [];
  onopen?: () => void;
  onmessage?: (event: { data: string }) => void;
  onclose?: (event: object) => void;

  constructor(readonly url: string) {
    FakeSocket.opened.push(this);
    setTimeout(() => {
      this.readyState = FakeSocket.OPEN;
      this.onopen?.();
    });
  }

  send(frame: string) {
    this.frames.push(frame);
    if (frame.startsWith('CONNECT')) {
      this.reply('CONNECTED\nversion:1.2\nheart-beat:0,0\n\n');
    }
  }

  reply(frame: string) {
    setTimeout(() => this.onmessage?.({ data: `${frame}\0` }));
  }

  close() {
    this.readyState = FakeSocket.CLOSED;
    this.onclose?.({ code: 1000, reason: '', wasClean: true });
  }

  sent(command: string) {
    return this.frames.filter((frame) => frame.startsWith(command));
  }
}

const bid: LaneMessage = {
  type: 'BID_PLACED',
  seq: 4,
  laneId: 5,
  serverTime: '2026-12-28T17:05:50Z',
  lotId: 7,
  amount: 1150,
  nextBid: 1200,
  leader: 'Bidder #4E1C07',
  closesAt: '2026-12-28T17:06:00Z',
  roundSeconds: 15,
  lotStatus: 'LIVE',
};

describe('LaneFeed', () => {
  beforeEach(() => {
    FakeSocket.opened = [];
    vi.stubGlobal('WebSocket', FakeSocket);
  });

  afterEach(() => vi.unstubAllGlobals());

  async function watch() {
    const messages: LaneMessage[] = [];
    const subscription = TestBed.inject(LaneFeed)
      .watch('5')
      .subscribe((message) => messages.push(message));
    const socket = await vi.waitFor(() => {
      const last = FakeSocket.opened.at(-1);
      expect(last?.sent('SUBSCRIBE')).toHaveLength(1);
      return last!;
    });
    return { messages, subscription, socket };
  }

  it('listens to one lane', async () => {
    const { socket } = await watch();
    expect(socket.url).toMatch(/^ws:.*\/ws$/);
    expect(socket.sent('SUBSCRIBE')[0]).toContain('destination:/topic/lanes/5\n');
  });

  it('gives messages from the server', async () => {
    const { socket, messages } = await watch();
    const id = /id:(.+)/.exec(socket.sent('SUBSCRIBE')[0])![1];
    socket.reply(
      `MESSAGE\nsubscription:${id}\nmessage-id:1\ndestination:/topic/lanes/5\n\n${JSON.stringify(bid)}`,
    );
    await vi.waitFor(() => expect(messages).toEqual([bid]));
  });

  it('says when the connection is lost and comes back by itself', async () => {
    const { socket } = await watch();
    const feed = TestBed.inject(LaneFeed);
    const connected = vi.fn();
    feed.connected$.subscribe(connected);
    expect(feed.lost()).toBe(false);
    connected.mockClear();

    socket.close();
    await vi.waitFor(() => expect(feed.lost()).toBe(true));
    expect(connected).not.toHaveBeenCalled();

    await vi.waitFor(() => expect(connected).toHaveBeenCalledOnce(), 4000);
    expect(feed.lost()).toBe(false);
    expect(FakeSocket.opened).toHaveLength(2);
    expect(FakeSocket.opened[1].sent('SUBSCRIBE')).toHaveLength(1);
  });

  it('asks the server to say that it is alive', async () => {
    const { socket } = await watch();
    expect(socket.sent('CONNECT')[0]).toMatch(/heart-beat:\d+,3000/);
  });

  it('stops listening when nobody watches', async () => {
    const { socket, subscription } = await watch();
    subscription.unsubscribe();
    expect(socket.sent('UNSUBSCRIBE')).toHaveLength(1);
  });
});
