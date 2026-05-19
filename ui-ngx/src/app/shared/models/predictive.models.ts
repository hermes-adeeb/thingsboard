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

import { BaseData } from '@shared/models/base-data';
import { TenantId } from '@shared/models/id/tenant-id';
import { DeviceProfileId } from '@shared/models/id/device-profile-id';

export enum PredictiveModelType {
  ANOMALY = 'ANOMALY',
  FAILURE_PROB = 'FAILURE_PROB',
  RUL = 'RUL'
}

export const predictiveModelTypeLabels = new Map<PredictiveModelType, string>([
  [PredictiveModelType.ANOMALY, 'predictive.type-anomaly'],
  [PredictiveModelType.FAILURE_PROB, 'predictive.type-failure-prob'],
  [PredictiveModelType.RUL, 'predictive.type-rul']
]);

export enum PredictiveModelStatus {
  TRAINING = 'TRAINING',
  READY = 'READY',
  FAILED = 'FAILED',
  STALE = 'STALE'
}

export interface PredictiveModelId {
  entityType: 'PREDICTIVE_MODEL';
  id: string;
}

export interface PredictiveModel extends BaseData<PredictiveModelId> {
  tenantId?: TenantId;
  deviceProfileId: DeviceProfileId;
  name: string;
  modelType: PredictiveModelType;
  status: PredictiveModelStatus;
  trainedAt?: number;
  externalModelId?: string;
  trainingMetadata?: any;
}

export interface PredictiveMaintenanceThresholds {
  anomalyScore: number;
  failureProbability: number;
}

export interface PredictiveMaintenanceConfig {
  enabled: boolean;
  telemetryKeys: string[];
  trainingWindowDays: number;
  retrainCron: string;
  thresholds: PredictiveMaintenanceThresholds;
}

export const defaultPredictiveMaintenanceConfig = (): PredictiveMaintenanceConfig => ({
  enabled: false,
  telemetryKeys: [],
  trainingWindowDays: 30,
  retrainCron: '0 0 3 ? * SUN',
  thresholds: {
    anomalyScore: 0.7,
    failureProbability: 0.5
  }
});
