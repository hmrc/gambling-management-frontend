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

package controllers.clientdetails

import base.SpecBase
import controllers.actions.*
import forms.clientdetails.RemoveClientFormProvider
import models.UserAnswers
import models.agent.AgentClient
import org.mockito.ArgumentMatchers.any
import pages.{AgentClientsPage, SelectedClientPage}
import play.api.mvc.PlayBodyParsers
import play.api.test.CSRFTokenHelper.*
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import services.{GamblingService, ManageService}
import uk.gov.hmrc.http.HeaderCarrier
import org.mockito.ArgumentCaptor
import org.mockito.Mockito.{verify, when}
import pages.clientdetails.RemoveClientPage

import scala.concurrent.ExecutionContext.Implicits.global
import scala.concurrent.Future

class RemoveClientControllerSpec extends SpecBase {

  private val app         = applicationBuilder().build()
  private val mcc         = app.injector.instanceOf[play.api.mvc.MessagesControllerComponents]
  private val bodyParsers = app.injector.instanceOf[PlayBodyParsers]
  private val view        = app.injector.instanceOf[views.html.clientdetails.RemoveClientView]

  private val client          = AgentClient("mgd", "RN1", Some("Acme Casinos"), Some("ref"))
  private val ua: UserAnswers =
    UserAnswers("internal-id").set(AgentClientsPage, List(client)).flatMap(_.set(SelectedClientPage, "RN1")).get

  private class StubManageService extends ManageService(null, null) {
    override def removeClient(regNumber: String, ua: UserAnswers)(using HeaderCarrier): Future[Unit] = Future.unit
  }

  private def controller = {
    val repo = org.mockito.Mockito.mock(classOf[SessionRepository])
    when(repo.set(any)).thenReturn(Future.successful(true))
    new RemoveClientController(
      mcc.messagesApi,
      repo,
      new FakeAgentIdentifierAction(bodyParsers),
      new PassThroughClientListCheckAction(),
      new FakeDataRetrievalAction(Some(ua)),
      new DataRequiredActionImpl(),
      new PassThroughHasClientGuard(new GamblingService(null), null, null),
      new RemoveClientFormProvider(),
      new StubManageService(),
      mcc,
      view
    )
  }

  private def controllerWithRepository(repo: SessionRepository) =
    new RemoveClientController(
      mcc.messagesApi,
      repo,
      new FakeAgentIdentifierAction(bodyParsers),
      new PassThroughClientListCheckAction(),
      new FakeDataRetrievalAction(Some(ua)),
      new DataRequiredActionImpl(),
      new PassThroughHasClientGuard(new GamblingService(null), null, null),
      new RemoveClientFormProvider(),
      new StubManageService(),
      mcc,
      view
    )

  "onPageLoad" - {
    "renders the confirmation page for a known client" in {
      val result = controller.onPageLoad("RN1")(addCSRFToken(FakeRequest()))
      status(result) mustBe OK
      contentAsString(result) must include("Acme Casinos")
    }

    "redirects to JourneyRecovery for an unknown client" in {
      val result = controller.onPageLoad("missing")(addCSRFToken(FakeRequest()))
      redirectLocation(result).value mustBe controllers.routes.JourneyRecoveryController.onPageLoad().url
    }
  }

  "onSubmit" - {

    "keeps the client in the list after submitting a removal request when Yes" in {
      val repo = org.mockito.Mockito.mock(classOf[SessionRepository])
      when(repo.set(any)).thenReturn(Future.successful(true))

      val request = FakeRequest().withFormUrlEncodedBody("value" -> "true")
      val result  = controllerWithRepository(repo).onSubmit("RN1")(request)

      redirectLocation(result).value mustBe controllers.agent.routes.ClientListController.onPageLoad().url

      flash(result).get("clientSuccess") mustBe Some("clientRemoved")
      val captor = ArgumentCaptor.forClass(classOf[UserAnswers])

      verify(repo, org.mockito.Mockito.times(2)).set(captor.capture())

      val savedAnswers = captor.getAllValues.get(1)

      savedAnswers.get(AgentClientsPage) mustBe Some(List(client))
      savedAnswers.get(SelectedClientPage) mustBe None
      savedAnswers.get(RemoveClientPage) mustBe None
    }

    "redirects back to search-for-a-client when No" in {
      val request = FakeRequest().withFormUrlEncodedBody("value" -> "false")
      val result  = controller.onSubmit("RN1")(request)
      redirectLocation(result).value mustBe controllers.agent.routes.ClientListController.onPageLoad().url
      flash(result).get("clientSuccess") mustBe None
    }

    "returns BadRequest when nothing is selected" in {
      val request = addCSRFToken(FakeRequest().withFormUrlEncodedBody())
      val result  = controller.onSubmit("RN1")(request)
      status(result) mustBe BAD_REQUEST
    }
  }
}
