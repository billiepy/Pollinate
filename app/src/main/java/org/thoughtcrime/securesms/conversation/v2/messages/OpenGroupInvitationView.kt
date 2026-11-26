package org.thoughtcrime.securesms.conversation.v2.messages

import android.content.Context
import android.content.res.ColorStateList
import android.util.AttributeSet
import android.widget.LinearLayout
import androidx.annotation.ColorInt
import androidx.core.content.ContextCompat
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.serialization.json.Json
import network.loki.messenger.R
import network.loki.messenger.databinding.ViewOpenGroupInvitationBinding
import org.session.libsession.messaging.utilities.UpdateMessageData
import org.session.libsession.utilities.CommunityUrlParser
import org.thoughtcrime.securesms.database.model.MessageRecord
import org.thoughtcrime.securesms.util.getAccentColor
import javax.inject.Inject

@AndroidEntryPoint
class OpenGroupInvitationView : LinearLayout {
    private val binding: ViewOpenGroupInvitationBinding by lazy { ViewOpenGroupInvitationBinding.bind(this) }
    private var data: UpdateMessageData.Kind.OpenGroupInvitation? = null

    @Inject
    lateinit var json: Json

    constructor(context: Context): super(context)
    constructor(context: Context, attrs: AttributeSet?): super(context, attrs)
    constructor(context: Context, attrs: AttributeSet?, defStyleAttr: Int): super(context, attrs, defStyleAttr)

    fun bind(message: MessageRecord, @ColorInt textColor: Int) {
        // FIXME: This is a really weird approach...
        val umd = UpdateMessageData.fromJSON(json, message.body)!!
        val data = umd.kind as UpdateMessageData.Kind.OpenGroupInvitation
        this.data = data
        val iconID = if (message.isOutgoing) R.drawable.ic_globe else R.drawable.ic_plus

        val backgroundColor = if (!message.isOutgoing) android.graphics.Color.parseColor("#0A84FF")
        else android.graphics.Color.parseColor("#26FFFFFF")

        with(binding){
            openGroupInvitationIconImageView.setImageResource(iconID)
            openGroupInvitationIconImageView.imageTintList = ColorStateList.valueOf(android.graphics.Color.WHITE)
            openGroupInvitationIconBackground.backgroundTintList = ColorStateList.valueOf(backgroundColor)
            openGroupTitleTextView.text = data.groupName
            openGroupURLTextView.text = CommunityUrlParser.trimQueryParameter(data.groupUrl)
            openGroupTitleTextView.setTextColor(android.graphics.Color.WHITE)
            openGroupJoinMessageTextView.setTextColor(android.graphics.Color.parseColor("#CCFFFFFF"))
            openGroupURLTextView.setTextColor(android.graphics.Color.parseColor("#99FFFFFF"))
        }
    }

    fun getCommunityInviteData(): Pair<String, String>? {
        val data = data ?: return null
        return (data.groupName to data.groupUrl)
    }
}
