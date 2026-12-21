import { HttpClient, HttpErrorResponse, HttpEventType, HttpHeaders } from '@angular/common/http';
import { inject, Injectable } from '@angular/core';
import { createParser } from 'eventsource-parser';
import { defer, Observable, retry, throwError, timer } from 'rxjs';

interface RunEvent {
  event: string;
  data: unknown;
}

@Injectable({ providedIn: 'root' })
export class RunEventsService {
  private readonly http = inject(HttpClient);

  listen(runId: string): Observable<RunEvent> {
    return defer(() => {
      let lastEventId = '';

      const connect = () => new Observable<RunEvent>(subscriber => {
        let readLength = 0;
        let ended = false;
        const parser = createParser({
          maxBufferSize: 1024 * 1024,
          onEvent: message => {
            try {
              const data: unknown = JSON.parse(message.data);
              if (message.id !== undefined) lastEventId = message.id;
              subscriber.next({ event: message.event ?? 'message', data });
              if (message.event === 'end') {
                ended = true;
                subscriber.complete();
              }
            } catch (error) {
              subscriber.error(error);
            }
          },
          onError: error => {
            if (error.type === 'max-buffer-size-exceeded') subscriber.error(error);
          },
        });

        let headers = new HttpHeaders({ Accept: 'text/event-stream' });
        if (lastEventId) headers = headers.set('Last-Event-ID', lastEventId);

        const subscription = this.http.get(`/api/v1/runs/${encodeURIComponent(runId)}/events`, {
          headers,
          observe: 'events',
          reportProgress: true,
          responseType: 'text',
        }).subscribe({
          next: event => {
            const text = event.type === HttpEventType.DownloadProgress
              ? event.partialText
              : event.type === HttpEventType.Response ? event.body ?? '' : '';
            if (text && text.length > readLength) {
              parser.feed(text.slice(readLength));
              readLength = text.length;
            }
          },
          error: error => subscriber.error(error),
          complete: () => {
            if (!ended) subscriber.error(new Error('Поток событий закрылся до события end'));
          },
        });
        return () => subscription.unsubscribe();
      });

      return defer(connect).pipe(retry({
        count: 3,
        delay: (error, count) => {
          if (error instanceof HttpErrorResponse && [401, 403, 404, 501].includes(error.status)) {
            return throwError(() => error);
          }
          return timer(count * 1000);
        },
      }));
    });
  }
}
