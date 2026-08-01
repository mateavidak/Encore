package com.example.evently.user;

import android.net.Uri;
import android.os.Bundle;
import android.widget.ImageView;
import android.widget.TextView;
import com.example.evently.R;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.model.IndividualTicket;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.example.evently.ui.QrBitmapGenerator;

/** Full-screen ticket presentation and QR code, independent from MainActivity. */
public final class TicketFullscreenActivity extends EventlyBaseActivity {
    private IndividualTicket ticket;
    private String name;
    @Override protected void onCreate(Bundle state){super.onCreate(state);ticket=(IndividualTicket)getIntent().getSerializableExtra(EventlyDestination.EXTRA_TICKET);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");if(ticket==null){finish();return;}setContentView(R.layout.activity_ticket_fullscreen);applySystemBarPadding(findViewById(R.id.ticketFullscreenRoot));findViewById(R.id.ticketFullscreenBack).setOnClickListener(v->finish());bindImage(findViewById(R.id.ticketFullscreenHero),ticket.imageUri);((TextView)findViewById(R.id.ticketFullscreenTitle)).setText(ticket.eventTitle);((TextView)findViewById(R.id.ticketFullscreenSection)).setText(ticket.section);((TextView)findViewById(R.id.ticketFullscreenSeat)).setText(ticket.seatDescription);((TextView)findViewById(R.id.ticketFullscreenLocation)).setText(getString(R.string.ticket_location,ticket.location));if(ticket.scanned)((TextView)findViewById(R.id.ticketFullscreenStatus)).setText(R.string.ticket_scanned);((ImageView)findViewById(R.id.ticketQrCode)).setImageBitmap(QrBitmapGenerator.create("EVENTLY|"+ticket.eventId+"|"+ticket.uniqueCode,720));}
    private void bindImage(ImageView view,String value){view.setScaleType(ImageView.ScaleType.CENTER_CROP);if(value!=null&&!value.trim().isEmpty())view.setImageURI(Uri.parse(value));else{view.setImageResource(R.drawable.create_event_tickets_illustration);int p=dp(36);view.setPadding(p,p,p,p);}}
}
