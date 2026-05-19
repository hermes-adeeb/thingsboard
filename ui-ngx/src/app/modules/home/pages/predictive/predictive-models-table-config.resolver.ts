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
import { ActivatedRouteSnapshot } from '@angular/router';
import { DatePipe } from '@angular/common';
import { TranslateService } from '@ngx-translate/core';

import {
  CellActionDescriptor,
  DateEntityTableColumn,
  EntityTableColumn,
  EntityTableConfig
} from '@home/models/entity/entities-table-config.models';
import { EntityType, entityTypeResources, entityTypeTranslations } from '@shared/models/entity-type.models';
import { Direction } from '@shared/models/page/sort-order';
import { PredictiveService } from '@core/http/predictive.service';
import {
  PredictiveModel,
  PredictiveModelStatus,
  predictiveModelTypeLabels
} from '@shared/models/predictive.models';

@Injectable()
export class PredictiveModelsTableConfigResolver {

  private readonly config: EntityTableConfig<PredictiveModel> = new EntityTableConfig<PredictiveModel>();

  constructor(private datePipe: DatePipe,
              private predictiveService: PredictiveService,
              private translate: TranslateService) {
    this.config.entityType = EntityType.PREDICTIVE_MODEL;
    this.config.entityTranslations = entityTypeTranslations.get(EntityType.PREDICTIVE_MODEL);
    this.config.entityResources = entityTypeResources.get(EntityType.PREDICTIVE_MODEL);
    this.config.detailsPanelEnabled = false;
    this.config.addEnabled = false;
    this.config.deleteEnabled = () => false;
    this.config.searchEnabled = true;
    this.config.defaultSortOrder = {property: 'createdTime', direction: Direction.DESC};

    this.config.entitiesFetchFunction = pageLink =>
      this.predictiveService.getModels(pageLink);

    this.config.columns.push(
      new DateEntityTableColumn<PredictiveModel>('createdTime', 'common.created-time', this.datePipe, '170px'),
      new EntityTableColumn<PredictiveModel>('name', 'predictive.name', '40%'),
      new EntityTableColumn<PredictiveModel>('modelType', 'predictive.model-type', '120px',
        entity => this.translate.instant(predictiveModelTypeLabels.get(entity.modelType) || entity.modelType)),
      new EntityTableColumn<PredictiveModel>('status', 'predictive.status', '100px',
        entity => entity.status),
      new EntityTableColumn<PredictiveModel>('trainedAt', 'predictive.trained-at', '170px',
        entity => entity.trainedAt ? (this.datePipe.transform(entity.trainedAt, 'yyyy-MM-dd HH:mm') || '—') : '—')
    );

    this.config.cellActionDescriptors = this.configureCellActions();
  }

  resolve(_route: ActivatedRouteSnapshot): EntityTableConfig<PredictiveModel> {
    return this.config;
  }

  private configureCellActions(): Array<CellActionDescriptor<PredictiveModel>> {
    return [
      {
        name: this.translate.instant('predictive.retrain'),
        icon: 'sync',
        isEnabled: model => model.status !== PredictiveModelStatus.TRAINING,
        onAction: ($event, model) => {
          $event?.stopPropagation();
          this.predictiveService.retrain(model.deviceProfileId.id).subscribe(() => this.config.updateData());
        }
      }
    ];
  }
}
