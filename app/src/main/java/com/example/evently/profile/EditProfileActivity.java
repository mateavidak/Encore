package com.example.evently.profile;

import android.content.Intent;
import android.net.Uri;
import android.os.Bundle;
import android.view.View;
import android.widget.EditText;
import android.widget.ImageView;
import android.widget.TextView;
import android.widget.Toast;
import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import com.example.evently.R;
import com.example.evently.auth.LoginActivity;
import com.example.evently.core.EventlyBaseActivity;
import com.example.evently.data.PasswordPolicy;
import com.example.evently.navigation.EventlyDestination;
import com.example.evently.navigation.LegacyScreenNavigator;
import com.google.firebase.auth.AuthCredential;
import com.google.firebase.auth.EmailAuthProvider;
import com.google.firebase.auth.FirebaseUser;
import com.google.firebase.auth.UserProfileChangeRequest;
import com.google.firebase.firestore.FieldValue;
import java.util.HashMap;
import java.util.Map;

/** Profile identity, image and password editing, independent from MainActivity. */
public final class EditProfileActivity extends EventlyBaseActivity {
    private String name,role;
    private Uri imageUri;
    private ActivityResultLauncher<String[]> imagePicker;
    @Override protected void onCreate(Bundle state){super.onCreate(state);name=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_NAME),"Evently");role=safeString(getIntent().getStringExtra(EventlyDestination.EXTRA_USER_ROLE),"user");imagePicker=registerForActivityResult(new ActivityResultContracts.OpenDocument(),uri->{if(uri==null)return;try{getContentResolver().takePersistableUriPermission(uri,Intent.FLAG_GRANT_READ_URI_PERMISSION);}catch(Exception ignored){}imageUri=uri;bindImage(uri.toString());});setContentView(R.layout.activity_edit_profile);applySystemBarPadding(findViewById(R.id.editProfileRoot));bindInitial();findViewById(R.id.editProfileBack).setOnClickListener(v->finish());findViewById(R.id.editProfileImageButton).setOnClickListener(v->imagePicker.launch(new String[]{"image/*"}));findViewById(R.id.editProfileSaveButton).setOnClickListener(v->save());}
    private void bindInitial(){FirebaseUser user=auth.getCurrentUser();imageUri=user==null?null:user.getPhotoUrl();((EditText)findViewById(R.id.editProfileNameInput)).setText(name);((TextView)findViewById(R.id.editProfileAvatarLetter)).setText(name.substring(0,1).toUpperCase());if(imageUri!=null)bindImage(imageUri.toString());if(user==null)return;firestore.collection("users").document(user.getUid()).get().addOnSuccessListener(document->{String first=safeString(document.getString("firstName"),name),last=safeString(document.getString("lastName"),"");String full=(first+" "+last).trim();if(!full.isEmpty()){((EditText)findViewById(R.id.editProfileNameInput)).setText(full);((TextView)findViewById(R.id.editProfileAvatarLetter)).setText(first.substring(0,1).toUpperCase());}String image=document.getString("profileImageUri");if(image!=null&&!image.trim().isEmpty()){imageUri=Uri.parse(image);bindImage(image);}});}
    private void bindImage(String value){ImageView image=findViewById(R.id.editProfileAvatarImage);image.setImageURI(Uri.parse(value));image.setVisibility(View.VISIBLE);findViewById(R.id.editProfileAvatarLetter).setVisibility(View.GONE);}
    private void save(){FirebaseUser user=auth.getCurrentUser();if(user==null){startActivity(new Intent(this, LoginActivity.class));finish();return;}String display=((EditText)findViewById(R.id.editProfileNameInput)).getText().toString().trim(),oldPassword=((EditText)findViewById(R.id.editOldPasswordInput)).getText().toString(),newPassword=((EditText)findViewById(R.id.editNewPasswordInput)).getText().toString(),confirmation=((EditText)findViewById(R.id.editConfirmPasswordInput)).getText().toString();if(display.isEmpty()){message(R.string.required_field_error);return;}if(!newPassword.isEmpty()||!confirmation.isEmpty()){if(oldPassword.isEmpty()){message(R.string.edit_profile_old_password_required);return;}if(!newPassword.equals(confirmation)){message(R.string.confirm_password_error);return;}if(!PasswordPolicy.isStrong(newPassword)){message(R.string.password_error);return;}reauthenticate(user,oldPassword,newPassword,display);return;}saveProfile(user,display,null);}
    private void reauthenticate(FirebaseUser user,String oldPassword,String newPassword,String display){String email=user.getEmail();if(email==null||email.trim().isEmpty()){message(R.string.auth_error_generic);return;}AuthCredential credential=EmailAuthProvider.getCredential(email,oldPassword);user.reauthenticate(credential).addOnSuccessListener(v->saveProfile(user,display,newPassword)).addOnFailureListener(e->message(R.string.auth_error_generic));}
    private void saveProfile(FirebaseUser user,String display,String newPassword){String[] parts=display.split("\\s+",2);Map<String,Object> updates=new HashMap<>();updates.put("firstName",parts[0]);updates.put("lastName",parts.length>1?parts[1]:"");updates.put("displayName",display);updates.put("updatedAt",FieldValue.serverTimestamp());if(imageUri!=null)updates.put("profileImageUri",imageUri.toString());UserProfileChangeRequest.Builder profile=new UserProfileChangeRequest.Builder().setDisplayName(display);if(imageUri!=null)profile.setPhotoUri(imageUri);user.updateProfile(profile.build()).addOnSuccessListener(v->firestore.collection("users").document(user.getUid()).update(updates).addOnSuccessListener(x->{if(newPassword==null)finishSave(display);else user.updatePassword(newPassword).addOnSuccessListener(y->finishSave(display)).addOnFailureListener(e->message(R.string.auth_error_generic));}).addOnFailureListener(e->message(R.string.auth_error_generic))).addOnFailureListener(e->message(R.string.auth_error_generic));}
    private void finishSave(String display){message(R.string.edit_profile_saved);LegacyScreenNavigator.open(this,EventlyDestination.PROFILE,display.split("\\s+")[0],role);finish();}
    private void message(int text){Toast.makeText(this,text,Toast.LENGTH_SHORT).show();}
}
