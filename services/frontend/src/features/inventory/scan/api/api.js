import { PRESIGNED_UPLOAD_ERROR_CODE, uploadToPresignedUrl } from '@/shared/lib';

export const PHOTO_UPLOAD_ERROR_CODE = PRESIGNED_UPLOAD_ERROR_CODE;

export const preparePhotoUpload = async (connector, file) => {
  const response = await connector.client.post(
    '/api/v1/smart-asset/commonFile/prepareUpload',
    {
      fileName: file.name,
      fileSize: file.size,
    },
  );

  return response.data;
};

export const uploadPhotoToPresignedUrl = async (uploadUrl, file) => {
  await uploadToPresignedUrl(uploadUrl, file);
};
