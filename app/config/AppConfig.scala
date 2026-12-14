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

package config

import javax.inject.{Inject, Singleton}
import play.api.Configuration
import play.api.mvc.RequestHeader

@Singleton
class AppConfig @Inject() (config: Configuration):

  val welshLanguageSupportEnabled: Boolean =
    config.getOptional[Boolean]("features.welsh-language-support").getOrElse(false)

  val variationsFrontend: String         = config.get[String]("urls.variationsFrontend")
  val landpFrontend: String              = config.get[String]("urls.landpFrontend")
  val filingFrontend: String             = config.get[String]("urls.filingFrontend")
  val makePaymentUrl: String             = config.get[String]("urls.makePayment")
  val loginUrl: String                   = config.get[String]("urls.login")
  val loginContinueUrl: String           = config.get[String]("urls.loginContinue")
  val signOutUrl: String                 = config.get[String]("urls.signOut")
  lazy val hmrcOnlineServiceDesk: String = config.get[String]("urls.hmrcOnlineServiceDesk")
  lazy val accountUrl: String            = config.get[String]("urls.account")
  val exitSurveyBaseUrl: String          = config.get[Service]("microservice.services.feedback-frontend").baseUrl
  val exitSurveyUrl: String              = s"$exitSurveyBaseUrl/feedback/gambling-management-frontend"
  val cacheTtl: Long                     = config.get[Int]("mongodb.timeToLiveInSeconds")
  val timeout: Int                       = config.get[Int]("timeout-dialog.timeout")
  val countdown: Int                     = config.get[Int]("timeout-dialog.countdown")
  val organisationBackUrl: String        = config.get[String]("urls.organisationUrl")

  val clientListPollIntervalSeconds: Int = config.get[Int]("client-list-check.poll.interval-seconds")
  val clientListPollMaxWaitSeconds: Int  = config.get[Int]("client-list-check.poll.max-wait-seconds")

  val host: String                                         = config.get[String]("host")
  private val contactHost                                  = config.get[String]("contact-frontend.host")
  private val contactFormServiceIdentifier                 = "gambling-management-frontend"
  def feedbackUrl(implicit request: RequestHeader): String =
    s"$contactHost/contact/beta-feedback?service=$contactFormServiceIdentifier&backUrl=${host + request.uri}"

  lazy val gamblingVariationsBaseUrl: String =
    s"${config.get[Service]("microservice.services.gambling-variations-frontend").baseUrl}/gambling-variations"

  lazy val portalHomeUrl = s"$host/home"

  lazy val addressLookupFrontendBaseUrl: String =
    config.get[Service]("microservice.services.address-lookup-frontend").baseUrl

  lazy val addressLookupHomeNavHref: String =
    config.get[String]("address-lookup.home-nav-href")

  private val accessibilityHost: String =
    config.get[Service]("microservice.services.accessibility-statement").baseUrl

  def accessibilityFooterUrl = s"$accessibilityHost/accessibility-statement/gambling-variations-frontend"

  lazy val addressLookupDeskProServiceName: String =
    config.get[String]("address-lookup.deskpro-service-name")

  lazy val addressLookupTimeoutAmount: Int =
    config.get[Int]("address-lookup.timeout-amount")

  lazy val addressLookupTimeoutUrl: String =
    config.get[String]("address-lookup.timeout-url")

  lazy val addressLookupTimeoutKeepAliveUrl: String =
    config.get[String]("address-lookup.timeout-keep-alive-url")
  lazy val retrieveAddressUrl: String               = addressLookupFrontendBaseUrl + "/api/v2/confirmed"
