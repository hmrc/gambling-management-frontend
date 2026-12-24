/*
 * Copyright 2026 HM Revenue & Customs
 *
 * Licensed under the Apache License, Version 2.0 (the "License");
 * you may not use this file except in compliance with the License.
 * You may obtain a copy of the License at
 *
 *     http://www.apache.org/licenses/LICENSE-2.0
 *
 * Unless required by applicable law or agreed to in writing, software
 * distributed under the License is distributed on an "AS IS" BASIS,
 * WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
 * See the License for the specific language governing permissions and
 * limitations under the License.
 */

package controllers.actions

import base.SpecBase
import models.UserAnswers
import models.businessdetails.ChrisSubmissionResponse
import models.requests.DataRequest
import pages.businessdetails.BusinessAddressConfirmationPage
import play.api.mvc.Result
import play.api.test.FakeRequest
import play.api.test.Helpers.*

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class AddressChangeCompleteActionSpec extends SpecBase {

  class Harness extends AddressChangeCompleteActionImpl {
    def callFilter[A](request: DataRequest[A]): Future[Option[Result]] = filter(request)
  }

  private def run(ua: UserAnswers): Option[Result] =
    new Harness().callFilter(DataRequest(FakeRequest(), "id", ua, isAgent = true)).futureValue

  "Address Change Complete Action" - {

    "redirects to check business details when the address change has been confirmed" in {
      val completed = agentUserAnswersWithBusinessDetails
        .set(BusinessAddressConfirmationPage, ChrisSubmissionResponse("ABC123", "2026-10-12T12:00:00"))
        .success
        .value

      val result = run(completed)

      redirectLocation(Future.successful(result.value)).value mustBe
        controllers.businessdetails.routes.CheckBusinessDetailsController.onPageLoad().url
    }

    "passes through when the address change has not been confirmed" in {
      run(agentUserAnswersWithBusinessDetails) mustBe None
    }
  }
}
