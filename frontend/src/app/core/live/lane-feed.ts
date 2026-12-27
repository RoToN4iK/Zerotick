import { Injectable } from '@angular/core';
import { RxStomp } from '@stomp/rx-stomp';
import { map, Observable } from 'rxjs';
import { LaneMessage } from '../api/lanes';

@Injectable({ providedIn: 'root' })
export class LaneFeed {
  private readonly stomp = new RxStomp();

  constructor() {
    this.stomp.configure({
      brokerURL: `${location.origin.replace('http', 'ws')}/ws`,
      reconnectDelay: 2000,
    });
    this.stomp.activate();
  }

  watch(laneId: number | string): Observable<LaneMessage> {
    return this.stomp
      .watch(`/topic/lanes/${laneId}`)
      .pipe(map((message) => JSON.parse(message.body) as LaneMessage));
  }
}
