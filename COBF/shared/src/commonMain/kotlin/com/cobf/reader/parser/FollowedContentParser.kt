package com.cobf.reader.parser

import com.cobf.reader.model.FollowedMember
import com.cobf.reader.model.FollowedTopic
import com.fleeksoft.ksoup.Ksoup

/**
 * Parses Invision Community's Manage Followed Content pages:
 * - `/forum/followed/?type=core_member`
 * - `/forum/followed/?type=forums_topic`
 */
class FollowedContentParser {

    fun parseFollowedMembers(html: String): List<FollowedMember> {
        val doc = Ksoup.parse(html)
        return doc.select("""#elFollowedContent ol.ipsDataList[data-role="tableRows"] > li.ipsDataItem""")
            .mapNotNull { li ->
                val link = li.selectFirst(".ipsDataItem_main h3 a") ?: return@mapNotNull null
                val name = link.text().trim()
                val profileUrl = link.attr("href").trim()

                val rawFollowId = li.attr("data-followid").removePrefix("member-").ifBlank { null }
                val buttonFollowId = li.selectFirst("""[data-controller="core.front.core.followButton"]""")
                    ?.attr("data-followid")
                    ?.ifBlank { null }
                val memberId = buttonFollowId ?: rawFollowId ?: UrlIds.extractMemberId(profileUrl)
                    ?: return@mapNotNull null

                val avatarUrl = li.selectFirst(".ipsDataItem_icon a.ipsUserPhoto img")
                    ?.attr("src")
                    ?.ifBlank { null }
                val notifyFrequency = li.selectFirst("""li[data-role="followFrequency"]""")
                    ?.text()
                    ?.trim()
                    ?.ifBlank { null }
                val followedAtIso = li.selectFirst("""li[data-role="followDate"] time""")
                    ?.attr("datetime")
                    ?.ifBlank { null }

                FollowedMember(
                    memberId = memberId,
                    name = name,
                    profileUrl = profileUrl,
                    avatarUrl = avatarUrl,
                    notifyFrequency = notifyFrequency,
                    followedAtIso = followedAtIso,
                )
            }
    }

    fun parseFollowedTopics(html: String): List<FollowedTopic> {
        val doc = Ksoup.parse(html)
        return doc.select("""#elFollowedContent ol.ipsDataList[data-role="tableRows"] > li.ipsDataItem""")
            .mapNotNull { li ->
                val link = li.selectFirst(".ipsDataItem_main h4.ipsDataItem_title a")
                    ?: li.selectFirst(".ipsDataItem_main .ipsDataItem_title a")
                    ?: li.selectFirst(".ipsDataItem_main h4 a")
                    ?: li.selectFirst(".ipsDataItem_main h3 a")
                    ?: return@mapNotNull null
                val title = link.text().trim()
                val url = link.attr("href").trim()

                val rawFollowId = li.attr("data-followid").removePrefix("topic-").ifBlank { null }
                val buttonFollowId = li.selectFirst("""[data-controller="core.front.core.followButton"]""")
                    ?.attr("data-followid")
                    ?.ifBlank { null }
                val topicId = buttonFollowId ?: rawFollowId ?: UrlIds.extractTopicId(url)
                    ?: return@mapNotNull null

                val notifyFrequency = li.selectFirst("""li[data-role="followFrequency"]""")
                    ?.text()
                    ?.trim()
                    ?.ifBlank { null }
                val followedAtIso = li.selectFirst("""li[data-role="followDate"] time""")
                    ?.attr("datetime")
                    ?.ifBlank { null }

                FollowedTopic(
                    topicId = topicId,
                    title = title,
                    url = url,
                    notifyFrequency = notifyFrequency,
                    followedAtIso = followedAtIso,
                )
            }
    }
}
