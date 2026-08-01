package com.example.evently.data;

import com.example.evently.model.SeatZone;
import java.util.ArrayList;
import java.util.List;

/** Shared venue-zone calculations for purchase and ticket presentation. */
public final class SeatZones {
    private SeatZones() {}
    public static List<SeatZone> build(int capacity){int rows=Math.max(1,(int)Math.ceil(capacity/16d));List<SeatZone> zones=new ArrayList<>();zones.add(new SeatZone("vip","VIP",1,Math.min(10,rows)));if(rows<=10)return zones;int parterEnd=Math.min(30,rows);zones.add(new SeatZone("parter","Parter",11,parterEnd));if(rows<=30)return zones;int balconyStart=Math.max(31,rows-19),start=31,number=1;while(start<balconyStart){int end=Math.min(start+19,balconyStart-1);zones.add(new SeatZone("zone_"+number,"Zona "+number,start,end));start=end+1;number++;}zones.add(new SeatZone("balcony","Balkon",balconyStart,rows));return zones;}
    public static SeatZone forRow(List<SeatZone> zones,int row){for(SeatZone zone:zones)if(zone.containsRow(row))return zone;return zones.get(zones.size()-1);}
    public static String section(int seatNumber){if(seatNumber<=5)return "A";if(seatNumber<=11)return "B";return "C";}
}
