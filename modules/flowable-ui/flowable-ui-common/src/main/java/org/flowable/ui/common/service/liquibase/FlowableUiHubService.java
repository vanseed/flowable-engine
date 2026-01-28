/* Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *      http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */
package org.flowable.ui.common.service.liquibase;

/**
 * This class is kept for backwards compatibility purposes.
 * In Liquibase 4.x, the Hub service has been removed.
 * This class is no longer needed but kept to avoid breaking changes.
 *
 * @author Filip Hrisafov
 * @deprecated Hub service is removed in Liquibase 4.x, this class is no longer used
 */
@Deprecated
public class FlowableUiHubService {

    public FlowableUiHubService() {
        // No-op constructor for backwards compatibility
    }

}
