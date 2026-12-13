import { preconnect } from "react-dom";
import { imageOrigin } from "./config/imageDelivery";
import { createBrowserRouter, createRoutesFromElements, Navigate, Outlet, Route, RouterProvider, ScrollRestoration } from "react-router-dom";
import { PublicLayout } from "./layouts/PublicLayout";
import { SellerLayout } from "./layouts/SellerLayout";
import { ProtectedRoute } from "./routes/ProtectedRoute";
import { AccountPage } from "./screens/account/AccountScreen";
import { SavedPage } from "./screens/account/SavedScreen";
import { AuthPage } from "./screens/auth/AuthScreen";
import { ForgotPasswordPage } from "./screens/auth/ForgotPasswordScreen";
import { SellerCustomers } from "./screens/seller/SellerCustomersScreen";
import { ClerkSsoCallbackPage } from "./screens/auth/ClerkSsoCallbackScreen";
import { NotFound } from "./screens/common/CommonScreens";
import { ChatProvider } from "./features/live-chat/ChatProvider";
import { MessagesPage } from "./screens/messages/MessagesScreen";
import { HomePage } from "./screens/home/HomeScreen";
import { PropertiesPage } from "./screens/properties/PropertiesScreen";
import { PropertyDetailPage } from "./screens/properties/PropertyDetailScreen";
import { EditRejectedProperty, PostProperty } from "./screens/seller/PostPropertyScreen";
import { SellerOverview } from "./screens/seller/SellerOverviewScreen";
import { SellerProperties } from "./screens/seller/SellerPropertiesScreen";
import { FAQPage, PrivacyPage, TermsPage } from "./screens/support/SupportScreens";
import { ChatWidget } from "./components/chat/ChatWidget";
import "./styles/index.css";

function NavigationFrame() {
  return (
    <ChatProvider>
      <Outlet />
      <ChatWidget />
      <ScrollRestoration />
    </ChatProvider>
  );
}

const router = createBrowserRouter(createRoutesFromElements(
      <Route element={<NavigationFrame />}>
        <Route element={<PublicLayout />}>
          <Route index element={<HomePage />} />
          <Route path="properties" element={<PropertiesPage />} />
          <Route path="properties/:id" element={<ProtectedRoute><PropertyDetailPage /></ProtectedRoute>} />
          <Route path="saved" element={<ProtectedRoute><SavedPage /></ProtectedRoute>} />
          <Route path="account" element={<ProtectedRoute><AccountPage /></ProtectedRoute>} />
          <Route path="messages" element={<ProtectedRoute><MessagesPage /></ProtectedRoute>} />
          <Route path="faq" element={<FAQPage />} />
          <Route path="terms" element={<TermsPage />} />
          <Route path="privacy" element={<PrivacyPage />} />
          <Route path="forgot-password" element={<ForgotPasswordPage />} />
        </Route>

        <Route path="login" element={<AuthPage mode="login" />} />
        <Route path="register" element={<AuthPage mode="register" />} />
        <Route path="sso-callback" element={<ClerkSsoCallbackPage />} />

        <Route path="seller" element={<ProtectedRoute><SellerLayout /></ProtectedRoute>}>
          <Route path="overview" element={<SellerOverview />} />
          <Route path="properties" element={<SellerProperties />} />
          <Route path="post" element={<PostProperty />} />
          <Route path="properties/:id/edit" element={<EditRejectedProperty />} />
          <Route path="properties/:id" element={<PropertyDetailPage owned />} />
          <Route path="customers" element={<SellerCustomers />} />
          <Route path="messages" element={<MessagesPage seller />} />
          <Route index element={<Navigate to="overview" replace />} />
        </Route>

        <Route path="*" element={<NotFound />} />
      </Route>
));

export default function App() {
  if (imageOrigin) preconnect(imageOrigin);
  return <RouterProvider router={router} />;
}
