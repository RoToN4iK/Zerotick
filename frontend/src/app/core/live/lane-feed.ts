import { Injectable, signal } from '@angular/core';
import { RxStomp, RxStompState } from '@stomp/rx-stomp';
import { filter, map, Observable, skip } from 'rxjs';
import { LaneMessage } from '../api/lanes';

@Injectable({ providedIn: 'root' })
export class LaneFeed {
  private readonly stomp = new RxStomp();

  readonly connected$ = this.stomp.connected$;
  readonly lost = signal(false);

  constructor() {
    this.stomp.connectionState$
      .pipe(
        skip(1),
        filter((state) => state === RxStompState.CLOSED),
      )
      .subscribe(() => this.lost.set(true));
    this.connected$.subscribe(() => this.lost.set(false));

    this.stomp.configure({
      brokerURL: `${location.origin.replace('http', 'ws')}/ws`,
      reconnectDelay: 2000,
      heartbeatIncoming: 3000,
      discardWebsocketOnCommFailure: true,
    });
    this.stomp.activate();
  }

  watch(laneId: number | string): Observable<LaneMessage> {
    return this.stomp
      .watch(`/topic/lanes/${laneId}`)
      .pipe(map((message) => JSON.parse(message.body) as LaneMessage));
  }
}
