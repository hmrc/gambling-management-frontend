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
import models.requests.{DataRequest, OptionalDataRequest}
import play.api.mvc.Result
import org.scalatest.EitherValues
import play.api.test.FakeRequest
import play.api.test.Helpers.*

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class DataRequiredActionSpec extends SpecBase with EitherValues {

  class Harness extends DataRequiredActionImpl {
    def callRefine[A](request: OptionalDataRequest[A]): Future[Either[Result, DataRequest[A]]] = refine(request)
  }

  private val landingUrl = controllers.agent.routes.ManageYourDetailsController.onPageLoad().url

  private def run(ua: Option[UserAnswers], isAgent: Boolean) =
    new Harness().callRefine(OptionalDataRequest(FakeRequest(), "id", ua, isAgent = isAgent)).futureValue

  private def redirectFor(ua: Option[UserAnswers], isAgent: Boolean): String =
    redirectLocation(Future.successful(run(ua, isAgent).left.value)).value

  "Data Required Action" - {

    "redirects an agent with no UserAnswers to the agent landing page" in {
      redirectFor(None, isAgent = true) mustBe landingUrl
    }

    "redirects an agent whose UserAnswers have no client list to the agent landing page" in {
      redirectFor(Some(emptyUserAnswers), isAgent = true) mustBe landingUrl
    }

    "passes an agent through when the client list is loaded" in {
      val ua = agentUserAnswersWithNoClients
      run(Some(ua), isAgent = true).value.userAnswers mustBe ua
    }

    "redirects an organisation with no UserAnswers to journey recovery" in {
      redirectFor(None, isAgent = false) mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
    }

    "passes an organisation through without a client list" in {
      val ua = emptyUserAnswers
      run(Some(ua), isAgent = false).value.userAnswers mustBe ua
    }
  }
}
