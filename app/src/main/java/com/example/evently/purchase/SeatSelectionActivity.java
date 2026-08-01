package com.example.evently.purchase;

import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import com.example.evently.R;
import com.example.evently.SeatMapView;
import com.example.evently.VenueOverviewView;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.SeatZones;
import com.example.evently.model.PurchasePayload;
import com.example.evently.model.SeatZone;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import java.text.NumberFormat;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/** Interactive venue and seat selection, independent from MainActivity. */
public final class SeatSelectionActivity extends EventlyBaseActivity {
    private PurchasePayload payload;
    private String name,role;
    private final Set<Integer> selection=new HashSet<>();
    private SeatMapView seatMap;
    @Override protected void onCreate(Bundle state){super.onCreate(state);payload=(PurchasePayload)getIntent().getSerializableExtra(EventlyDestination.EXTRA_PURCHASE);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");role=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE),"user");if(payload==null){finish();return;}setContentView(R.layout.activity_seat_selection);applySystemBarPadding(findViewById(R.id.seatSelectionRoot));setup();}
    private void setup(){findViewById(R.id.seatSelectionBack).setOnClickListener(v->{View detail=findViewById(R.id.seatDetailContainer);if(detail.getVisibility()==View.VISIBLE){detail.setVisibility(View.GONE);findViewById(R.id.venueOverviewContainer).setVisibility(View.VISIBLE);((ScrollView)findViewById(R.id.seatSelectionRoot)).scrollTo(0,0);}else finish();});((TextView)findViewById(R.id.seatSelectionEventTitle)).setText(payload.title);seatMap=findViewById(R.id.seatMap);Set<Integer> occupied=new HashSet<>(payload.occupiedSeats);selection.addAll(payload.selectedSeats);seatMap.configure(payload.capacity,occupied,selected->{selection.clear();selection.addAll(selected);renderSelection();});seatMap.setSelectedSeats(selection);VenueOverviewView overview=findViewById(R.id.venueOverviewMap);List<String> names=new ArrayList<>();for(SeatZone zone:payload.seatZones)names.add(zone.name);overview.configure(names,(zoneIndex,sectionIndex)->{SeatZone zone=payload.seatZones.get(zoneIndex);seatMap.showRows(zone.startRow,zone.endRow);seatMap.showColumns(sectionIndex);findViewById(R.id.venueOverviewContainer).setVisibility(View.GONE);findViewById(R.id.seatDetailContainer).setVisibility(View.VISIBLE);((TextView)findViewById(R.id.seatZoneHeading)).setText(getString(R.string.seat_section_heading,zone.name,String.valueOf((char)('A'+sectionIndex))));findViewById(R.id.seatDetailContainer).post(()->((ScrollView)findViewById(R.id.seatSelectionRoot)).scrollTo(0,0));});renderSelection();findViewById(R.id.seatSelectionContinue).setOnClickListener(v->{if(selection.isEmpty())return;PurchasePayload next=PurchasePayload.seatSelection(payload.eventId,payload.title,payload.date,payload.time,payload.venue,payload.capacity,payload.seatZones,occupied,selection);next.mode="seated";LegacyScreenNavigator.openPurchase(this,EventlyDestination.PAYMENT,next,name,role);});}
    private void renderSelection(){LinearLayout list=findViewById(R.id.selectedSeatsList);list.removeAllViews();TextView button=findViewById(R.id.seatSelectionContinue);View totalRow=findViewById(R.id.seatSelectionTotalRow);boolean selected=!selection.isEmpty();button.setEnabled(selected);button.setAlpha(selected?1f:.55f);totalRow.setVisibility(selected?View.VISIBLE:View.GONE);if(!selected){TextView empty=text(getString(R.string.seat_selected_empty),14,R.color.evently_muted,false);empty.setBackgroundResource(R.drawable.admin_event_card_background);empty.setPadding(dp(16),dp(18),dp(16),dp(18));list.addView(empty);return;}List<Integer> sorted=new ArrayList<>(selection);sorted.sort(Integer::compareTo);double total=0;for(int index:sorted){int row=seatMap.rowForSeat(index),number=seatMap.numberInRow(index);SeatZone zone=SeatZones.forRow(payload.seatZones,row);total+=zone.price;addRow(list,getString(R.string.seat_row_number,row,number),zone.name+" "+SeatZones.section(number),zone.price);}((TextView)findViewById(R.id.seatSelectionTotal)).setText(formatRsd(total));}
    private void addRow(LinearLayout list,String seatLabel,String zoneLabel,double price){LinearLayout row=new LinearLayout(this);LinearLayout.LayoutParams params=new LinearLayout.LayoutParams(-1,-2);params.setMargins(0,0,0,dp(8));row.setLayoutParams(params);row.setBackgroundResource(R.drawable.admin_event_card_background);row.setGravity(Gravity.CENTER_VERTICAL);row.setPadding(dp(16),dp(13),dp(16),dp(13));LinearLayout labels=new LinearLayout(this);labels.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));labels.setOrientation(LinearLayout.VERTICAL);TextView seat=text(seatLabel,14,R.color.evently_ink,true);TextView zone=text(zoneLabel,12,R.color.evently_muted,false);zone.setPadding(0,dp(3),0,0);labels.addView(seat);labels.addView(zone);row.addView(labels);row.addView(text(formatRsd(price),15,R.color.evently_purple,true));list.addView(row);}
    private TextView text(String value,int size,int color,boolean bold){TextView view=new TextView(this);view.setText(value);view.setTextSize(size);view.setTextColor(getColor(color));if(bold)view.setTypeface(null,android.graphics.Typeface.BOLD);return view;}
    private String formatRsd(double amount){NumberFormat format=NumberFormat.getNumberInstance(new Locale("sr","RS"));format.setMinimumFractionDigits(amount%1==0?0:2);format.setMaximumFractionDigits(2);return format.format(amount)+" RSD";}
}
