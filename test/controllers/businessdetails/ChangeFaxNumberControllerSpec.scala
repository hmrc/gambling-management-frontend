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

package controllers.businessdetails

import base.SpecBase
import forms.businessdetails.ChangeFaxNumberFormProvider
import models.{BusinessDetails, NormalMode, UserAnswers}
import org.mockito.ArgumentMatchers.any
import org.mockito.Mockito.when
import org.scalatestplus.mockito.MockitoSugar
import play.api.inject.bind
import play.api.mvc.Call
import play.api.test.FakeRequest
import play.api.test.Helpers.*
import repositories.SessionRepository
import views.html.businessdetails.ChangeFaxNumberView
import org.jsoup.Jsoup
import pages.BusinessDetailsPage
import pages.businessdetails.ChangeFaxNumberPage

import scala.concurrent.Future

class ChangeFaxNumberControllerSpec extends SpecBase with MockitoSugar {

  def onwardRoute = Call("GET", "/foo")

  val formProvider = new ChangeFaxNumberFormProvider()
  val form         = formProvider()

  lazy val changeFaxNumberRoute = routes.ChangeFaxNumberController.onPageLoad().url

  "ChangeFaxNumber Controller" - {

    "must return OK and the correct view for a GET" in {

      val application = applicationBuilder(userAnswers = Some(agentUserAnswersWithBusinessDetails)).build()

      running(application) {
        val request = FakeRequest(GET, changeFaxNumberRoute)

        val result = route(application, request).value

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual
          "What is the fax number for this business?"

        doc.select("#value").`val`() mustEqual ""

        doc.select(".govuk-button").text() mustEqual
          "Continue"
      }
    }

    "must populate the view correctly on a GET when the question has previously been answered" in {

      val userAnswers =
        agentUserAnswersWithBusinessDetails
          .set(ChangeFaxNumberPage, "01234567890")
          .success
          .value

      val application = applicationBuilder(userAnswers = Some(userAnswers)).build()

      running(application) {
        val request = FakeRequest(GET, changeFaxNumberRoute)

        val result = route(application, request).value

        status(result) mustEqual OK

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual
          "What is the fax number for this business?"

        doc.select("#value").`val`() mustEqual
          "01234567890"

        doc.select(".govuk-button").text() mustEqual
          "Continue"
      }
    }

    "must redirect when valid data is submitted" in {

      val mockSessionRepository = mock[SessionRepository]

      when(mockSessionRepository.set(any()))
        .thenReturn(Future.successful(true))

      val application =
        applicationBuilder(userAnswers = Some(agentUserAnswersWithBusinessDetails))
          .overrides(
            bind[SessionRepository].toInstance(mockSessionRepository)
          )
          .build()

      running(application) {

        val request =
          FakeRequest(POST, changeFaxNumberRoute)
            .withFormUrlEncodedBody(
              ("value", "01234567890")
            )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER
      }
    }

    "must return a Bad Request and errors when invalid data is submitted" in {

      val application = applicationBuilder(userAnswers = Some(agentUserAnswersWithBusinessDetails)).build()

      running(application) {
        val request =
          FakeRequest(POST, changeFaxNumberRoute)
            .withFormUrlEncodedBody(
              ("value", "")
            )

        val result = route(application, request).value

        status(result) mustEqual BAD_REQUEST

        val doc = Jsoup.parse(contentAsString(result))

        doc.select("h1").text() mustEqual
          "What is the fax number for this business?"

        doc.select(".govuk-error-summary").size() mustBe 1

        doc.select(".govuk-error-message").text() must not be empty
      }
    }

    "must redirect to the agent landing page for a GET if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request = FakeRequest(GET, changeFaxNumberRoute)

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
      }
    }

    "must redirect to the agent landing page for a POST if no existing data is found" in {

      val application = applicationBuilder(userAnswers = None).build()

      running(application) {
        val request =
          FakeRequest(POST, changeFaxNumberRoute)
            .withFormUrlEncodedBody(
              ("value", "01234567890")
            )

        val result = route(application, request).value

        status(result) mustEqual SEE_OTHER

        redirectLocation(result).value mustEqual
          controllers.agent.routes.ManageYourDetailsController.onPageLoad().url
      }
    }

    "must redirect an organisation to the access denied page (agent-only page)" in {

      val application =
        organisationDeniedApplicationBuilder(userAnswers = Some(agentUserAnswersWithBusinessDetails)).build()

      running(application) {
        val result = route(application, FakeRequest(GET, changeFaxNumberRoute)).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual controllers.routes.AccessDeniedController.onPageLoad().url
      }
    }

    "must redirect to check business details for a GET if business details have not been retrieved" in {
      val application = applicationBuilder(userAnswers = Some(agentUserAnswersWithNoClients)).build()
      running(application) {
        val request = FakeRequest(GET, changeFaxNumberRoute)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.CheckBusinessDetailsController.onPageLoad().url
      }
    }

    "must redirect to check business details for a POST if business details have not been retrieved" in {
      val application = applicationBuilder(userAnswers = Some(agentUserAnswersWithNoClients)).build()
      running(application) {
        val request = FakeRequest(POST, changeFaxNumberRoute)
        val result  = route(application, request).value

        status(result) mustEqual SEE_OTHER
        redirectLocation(result).value mustEqual routes.CheckBusinessDetailsController.onPageLoad().url
      }
    }
  }
}
