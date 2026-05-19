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

import { Component, DestroyRef, forwardRef, Input, OnInit } from '@angular/core';
import { ControlValueAccessor, NG_VALUE_ACCESSOR, UntypedFormBuilder, UntypedFormGroup, Validators } from '@angular/forms';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import {
  defaultPredictiveMaintenanceConfig,
  PredictiveMaintenanceConfig
} from '@shared/models/predictive.models';

@Component({
  selector: 'tb-predictive-maintenance-config',
  templateUrl: './predictive-maintenance-config.component.html',
  styleUrls: ['./predictive-maintenance-config.component.scss'],
  providers: [{
    provide: NG_VALUE_ACCESSOR,
    useExisting: forwardRef(() => PredictiveMaintenanceConfigComponent),
    multi: true
  }],
  standalone: false
})
export class PredictiveMaintenanceConfigComponent implements ControlValueAccessor, OnInit {

  predictiveForm: UntypedFormGroup;

  @Input()
  disabled: boolean;

  private propagateChange: (v: any) => void = () => {};

  constructor(private fb: UntypedFormBuilder,
              private destroyRef: DestroyRef) {}

  ngOnInit(): void {
    const initial = defaultPredictiveMaintenanceConfig();
    this.predictiveForm = this.fb.group({
      enabled: [initial.enabled],
      telemetryKeys: [initial.telemetryKeys],
      trainingWindowDays: [initial.trainingWindowDays, [Validators.min(7)]],
      retrainCron: [initial.retrainCron],
      thresholds: this.fb.group({
        anomalyScore: [initial.thresholds.anomalyScore, [Validators.min(0), Validators.max(1)]],
        failureProbability: [initial.thresholds.failureProbability, [Validators.min(0), Validators.max(1)]]
      })
    });

    this.predictiveForm.valueChanges.pipe(takeUntilDestroyed(this.destroyRef))
      .subscribe(value => this.propagateChange(this.predictiveForm.valid ? value : null));
  }

  registerOnChange(fn: any): void {
    this.propagateChange = fn;
  }

  registerOnTouched(_fn: any): void {}

  setDisabledState(isDisabled: boolean): void {
    this.disabled = isDisabled;
    if (this.disabled) {
      this.predictiveForm?.disable({emitEvent: false});
    } else {
      this.predictiveForm?.enable({emitEvent: false});
    }
  }

  writeValue(value: PredictiveMaintenanceConfig | null): void {
    const merged = {...defaultPredictiveMaintenanceConfig(), ...(value || {})};
    this.predictiveForm?.patchValue(merged, {emitEvent: false});
  }
}
