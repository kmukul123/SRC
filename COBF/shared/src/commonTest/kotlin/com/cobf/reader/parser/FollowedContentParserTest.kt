package com.cobf.reader.parser

import kotlin.test.Test
import kotlin.test.assertEquals

class FollowedContentParserTest {

    private val parser = FollowedContentParser()

    @Test
    fun parsesFollowedMembers() {
        val html = """
            <div id="elFollowedContent">
              <ol class="ipsDataList" data-role="tableRows">
                <li class="ipsDataItem" data-controller="core.front.system.manageFollowed" data-followid="member-55">
                  <div class="ipsDataItem_icon">
                    <a class="ipsUserPhoto" href="https://thecobf.com/forum/profile/55-warren/">
                      <img src="https://thecobf.com/uploads/warren.png" />
                    </a>
                  </div>
                  <div class="ipsDataItem_main">
                    <h3><a href="https://thecobf.com/forum/profile/55-warren/">Warren</a></h3>
                    <ul>
                      <li data-role="followFrequency">Immediate notification</li>
                      <li data-role="followDate"><time datetime="2026-03-01T12:00:00Z">Mar 1</time></li>
                    </ul>
                  </div>
                  <div data-controller="core.front.core.followButton" data-followapp="core" data-followarea="member" data-followid="55"></div>
                </li>
              </ol>
            </div>
        """.trimIndent()

        val members = parser.parseFollowedMembers(html)
        assertEquals(1, members.size)
        val m = members[0]
        assertEquals("55", m.memberId)
        assertEquals("Warren", m.name)
        assertEquals("https://thecobf.com/forum/profile/55-warren/", m.profileUrl)
        assertEquals("https://thecobf.com/uploads/warren.png", m.avatarUrl)
        assertEquals("Immediate notification", m.notifyFrequency)
        assertEquals("2026-03-01T12:00:00Z", m.followedAtIso)
    }

    @Test
    fun parsesFollowedTopics() {
        val html = """
            <div id="elFollowedContent">
              <ol class="ipsDataList" data-role="tableRows">
                <li class="ipsDataItem" data-controller="core.front.system.manageFollowed">
                  <div class="ipsDataItem_main">
                    <h4 class="ipsDataItem_title">
                      <a href="https://thecobf.com/forum/topic/14738-boc-boston-omaha/">BOC - Boston Omaha</a>
                    </h4>
                    <ul>
                      <li data-role="followFrequency">No notifications</li>
                      <li data-role="followDate"><time datetime="2026-05-10T08:30:00Z">May 10</time></li>
                    </ul>
                  </div>
                  <div data-controller="core.front.core.followButton" data-followapp="forums" data-followarea="topic" data-followid="14738"></div>
                </li>
              </ol>
            </div>
        """.trimIndent()

        val topics = parser.parseFollowedTopics(html)
        assertEquals(1, topics.size)
        val t = topics[0]
        assertEquals("14738", t.topicId)
        assertEquals("BOC - Boston Omaha", t.title)
        assertEquals("No notifications", t.notifyFrequency)
    }
}
