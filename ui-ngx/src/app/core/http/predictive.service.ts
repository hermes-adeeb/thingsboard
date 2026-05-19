///
/// Copyright © 2016-2026 The Thingsboard Authors
///
/// Licensed under the Apache License, Version 2.0 (the "License");
/// you may not use this file except in compliance with the License.
/// You may obtain a copy of the License at
///
///     http://www.apache.org/licenses/LICENSE-2.0
///
/// Unless required by applicable law or agreed to in writing, software
/// distributed under the License is distributed on an "AS IS" BASIS,
/// WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
/// See the License for the specific language governing permissions and
/// limitations under the License.
///

import { Injectable } from '@angular/core';
import { HttpClient } from '@angular/common/http';
import { Observable } from 'rxjs';
import { defaultHttpOptionsFromConfig, RequestConfig } from '@core/http/http-utils';
import { PageLink } from '@shared/models/page/page-link';
import { PageData } from '@shared/models/page/page-data';
import {
  PredictiveMaintenanceConfig,
  PredictiveModel,
  PredictiveModelType
} from '@shared/models/predictive.models';

@Injectable({
  providedIn: 'root'
})
export class PredictiveService {

  constructor(private http: HttpClient) {}

  public enablePredictive(deviceProfileId: string, config: PredictiveMaintenanceConfig, requestConfig?: RequestConfig): Observable<any> {
    return this.http.post(`/api/predictive/${deviceProfileId}/enable`, config, defaultHttpOptionsFromConfig(requestConfig));
  }

  public disablePredictive(deviceProfileId: string, requestConfig?: RequestConfig): Observable<any> {
    return this.http.post(`/api/predictive/${deviceProfileId}/disable`, null, defaultHttpOptionsFromConfig(requestConfig));
  }

  public retrain(deviceProfileId: string, requestConfig?: RequestConfig): Observable<any> {
    return this.http.post(`/api/predictive/${deviceProfileId}/retrain`, null, defaultHttpOptionsFromConfig(requestConfig));
  }

  public getModels(pageLink: PageLink, deviceProfileId?: string, requestConfig?: RequestConfig): Observable<PageData<PredictiveModel>> {
    let url = `/api/predictive/models${pageLink.toQuery()}`;
    if (deviceProfileId) {
      url += `&deviceProfileId=${deviceProfileId}`;
    }
    return this.http.get<PageData<PredictiveModel>>(url, defaultHttpOptionsFromConfig(requestConfig));
  }

  public getLatestScore(deviceId: string, modelType: PredictiveModelType, requestConfig?: RequestConfig): Observable<any[]> {
    return this.http.get<any[]>(`/api/predictive/scores/latest?deviceId=${deviceId}&modelType=${modelType}`,
      defaultHttpOptionsFromConfig(requestConfig));
  }
}
